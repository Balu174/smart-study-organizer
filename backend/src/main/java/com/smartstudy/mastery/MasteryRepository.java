package com.smartstudy.mastery;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** concept_mastery, mastery_events and adaptation_decisions. Every query is scoped to the user. */
@Repository
public class MasteryRepository {

    /** Attempts on a concept: the question's primary concept or a linked one. */
    static final String ON_CONCEPT = """
            (q.primary_concept_id = :c OR EXISTS (SELECT 1 FROM question_concepts qc WHERE qc.question_id = q.id AND qc.concept_id = :c))""";

    private final NamedParameterJdbcTemplate jdbc;

    public MasteryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<MasteryRow> lock(UUID userId, UUID conceptId) {
        return jdbc.query("SELECT * FROM concept_mastery WHERE user_id = :u AND concept_id = :c FOR UPDATE",
                Map.of("u", userId, "c", conceptId), (rs, i) -> map(rs)).stream().findFirst();
    }

    public Optional<MasteryRow> find(UUID userId, UUID conceptId) {
        return jdbc.query("SELECT * FROM concept_mastery WHERE user_id = :u AND concept_id = :c",
                Map.of("u", userId, "c", conceptId), (rs, i) -> map(rs)).stream().findFirst();
    }

    public Optional<String> domainOf(UUID conceptId) {
        return jdbc.queryForList("SELECT domain FROM concepts WHERE id = :c", Map.of("c", conceptId), String.class).stream().findFirst();
    }

    public List<MasteryRow> due(UUID userId, Instant now) {
        return jdbc.query("""
                SELECT * FROM concept_mastery WHERE user_id = :u AND state IN ('DEMONSTRATED_UNDERSTANDING', 'MASTERED')
                AND next_review_at <= :now FOR UPDATE""",
                new MapSqlParameterSource("u", userId).addValue("now", Timestamp.from(now)), (rs, i) -> map(rs));
    }

    public void save(MasteryRow m) {
        var p = new MapSqlParameterSource("u", m.userId).addValue("c", m.conceptId).addValue("d", m.domain)
                .addValue("state", m.state.name()).addValue("score", m.score).addValue("graded", m.graded)
                .addValue("types", m.typesSeen.toArray(String[]::new)).addValue("distinct", m.distinctTypes())
                .addValue("appS", m.applicationSuccesses).addValue("appM", m.applicationMisses).addValue("newQ", m.newQuestionSuccesses)
                .addValue("days", m.evidenceDays).addValue("last", ts(m.lastEvidenceAt)).addValue("dem", ts(m.demonstratedAt))
                .addValue("mas", ts(m.masteredAt)).addValue("next", ts(m.nextReviewAt)).addValue("ret", ts(m.retentionPassedAt))
                .addValue("interval", m.reviewIntervalDays).addValue("cc", m.consecutiveCorrect).addValue("ci", m.consecutiveIncorrect)
                .addValue("err", m.lastErrorCategory).addValue("pace", m.paceLevel).addValue("override", m.paceOverride)
                .addValue("diff", m.difficultyPreference).addValue("style", m.explanationStyle);
        jdbc.update("""
                INSERT INTO concept_mastery (user_id, concept_id, domain, state, mastery_score, graded_attempts, question_types_seen,
                    distinct_question_types, application_successes, application_misses, new_question_successes, evidence_days,
                    last_evidence_at, demonstrated_at, mastered_at, next_review_at, retention_passed_at, review_interval_days,
                    consecutive_correct, consecutive_incorrect, last_error_category, pace_level, student_pace_override,
                    difficulty_preference, explanation_style)
                VALUES (:u, :c, :d, :state, :score, :graded, :types, :distinct, :appS, :appM, :newQ, :days, :last, :dem, :mas, :next, :ret,
                    :interval, :cc, :ci, :err, :pace, :override, :diff, :style)
                ON CONFLICT (user_id, concept_id) DO UPDATE SET state = :state, mastery_score = :score, graded_attempts = :graded,
                    question_types_seen = :types, distinct_question_types = :distinct, application_successes = :appS,
                    application_misses = :appM, new_question_successes = :newQ, evidence_days = :days, last_evidence_at = :last,
                    demonstrated_at = :dem, mastered_at = :mas, next_review_at = :next, retention_passed_at = :ret,
                    review_interval_days = :interval, consecutive_correct = :cc, consecutive_incorrect = :ci, last_error_category = :err,
                    pace_level = :pace, student_pace_override = :override, difficulty_preference = :diff, explanation_style = :style,
                    version = concept_mastery.version + 1, updated_at = now()""", p);
    }

    public void insertEvent(MasteryRow m, String type, UUID attemptId, Double outcome, MasteryEngine.Result r) {
        jdbc.update("""
                INSERT INTO mastery_events (user_id, concept_id, event_type, attempt_id, outcome, score_before, score_after,
                    state_before, state_after, explanation)
                VALUES (:u, :c, :t, :a, :o, :sb, :sa, :stb, :sta, :e)""",
                new MapSqlParameterSource("u", m.userId).addValue("c", m.conceptId).addValue("t", type).addValue("a", attemptId)
                        .addValue("o", outcome).addValue("sb", r.scoreBefore()).addValue("sa", r.scoreAfter())
                        .addValue("stb", r.before().name()).addValue("sta", r.after().name()).addValue("e", r.explanation()));
    }

    public record QuestionFacts(String type, String cognitiveLevel, boolean application) {}

    public QuestionFacts question(UUID questionId) {
        return jdbc.queryForObject("SELECT question_type, cognitive_level, is_application FROM questions WHERE id = :q", Map.of("q", questionId),
                (rs, i) -> new QuestionFacts(rs.getString(1), rs.getString(2), rs.getBoolean(3)));
    }

    /** True when the student had never submitted an answer to this question before this attempt. */
    public boolean firstTimeQuestion(UUID userId, UUID questionId, UUID attemptId) {
        Integer n = jdbc.queryForObject("""
                SELECT count(*) FROM attempts WHERE user_id = :u AND question_id = :q AND submitted AND id <> :a""",
                Map.of("u", userId, "q", questionId, "a", attemptId), Integer.class);
        return n == null || n == 0;
    }

    public record RecentAttempt(boolean correct, int hintsUsed, String errorCategory, String cognitiveLevel) {}

    /** Submitted answers on the concept, newest first. */
    public List<RecentAttempt> recent(UUID userId, UUID conceptId, int limit) {
        return jdbc.query("""
                SELECT a.is_correct, a.hints_used, a.error_category, q.cognitive_level FROM attempts a JOIN questions q ON q.id = a.question_id
                WHERE a.user_id = :u AND a.submitted AND a.is_correct IS NOT NULL AND """ + ON_CONCEPT + """
                 ORDER BY a.updated_at DESC, a.created_at DESC LIMIT :n""",
                new MapSqlParameterSource("u", userId).addValue("c", conceptId).addValue("n", limit),
                (rs, i) -> new RecentAttempt(rs.getBoolean(1), rs.getInt(2), rs.getString(3), rs.getString(4)));
    }

    public boolean correctOnLowerLevels(UUID userId, UUID conceptId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM attempts a JOIN questions q ON q.id = a.question_id
                WHERE a.user_id = :u AND a.submitted AND a.is_correct AND q.cognitive_level IN ('RECALL', 'UNDERSTAND') AND """ + ON_CONCEPT + ")",
                Map.of("u", userId, "c", conceptId), Boolean.class));
    }

    public void setAttemptCategory(UUID userId, UUID attemptId, String category) {
        jdbc.update("UPDATE attempts SET error_category = :e WHERE id = :a AND user_id = :u", Map.of("e", category, "a", attemptId, "u", userId));
    }

    /** A REQUIRED prerequisite (visible to the user) with score below 0.6 or no evidence yet. */
    public boolean weakRequiredPrerequisite(UUID userId, UUID conceptId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM concept_prerequisites cp
                    LEFT JOIN concept_mastery m ON m.concept_id = cp.prerequisite_concept_id AND m.user_id = :u
                    WHERE cp.concept_id = :c AND cp.strength = 'REQUIRED' AND (cp.added_by_user_id IS NULL OR cp.added_by_user_id = :u)
                    AND (m.concept_id IS NULL OR m.graded_attempts = 0 OR m.mastery_score < 0.6))""",
                Map.of("u", userId, "c", conceptId), Boolean.class));
    }

    public boolean recentDecision(UUID userId, UUID conceptId, String decision, Instant since) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM adaptation_decisions WHERE user_id = :u AND concept_id = :c AND decision = :d AND created_at >= :s)""",
                new MapSqlParameterSource("u", userId).addValue("c", conceptId).addValue("d", decision).addValue("s", Timestamp.from(since)),
                Boolean.class));
    }

    public void insertDecision(UUID userId, UUID conceptId, String decision, String code, String text, boolean applied, boolean overridden) {
        jdbc.update("""
                INSERT INTO adaptation_decisions (user_id, concept_id, decision, reason_code, reason_text, applied, student_overridden)
                VALUES (:u, :c, :d, :code, :t, :a, :o)""",
                new MapSqlParameterSource("u", userId).addValue("c", conceptId).addValue("d", decision).addValue("code", code)
                        .addValue("t", text).addValue("a", applied).addValue("o", overridden));
    }

    public List<Map<String, Object>> events(UUID userId, UUID conceptId, int limit) {
        return jdbc.queryForList("""
                SELECT e.event_type AS type, e.outcome, e.score_before AS "scoreBefore", e.score_after AS "scoreAfter",
                       e.state_before AS "stateBefore", e.state_after AS "stateAfter", e.explanation, e.created_at AS "at",
                       q.question_type AS "questionType"
                FROM mastery_events e LEFT JOIN attempts a ON a.id = e.attempt_id LEFT JOIN questions q ON q.id = a.question_id
                WHERE e.user_id = :u AND e.concept_id = :c ORDER BY e.created_at DESC LIMIT :n""",
                new MapSqlParameterSource("u", userId).addValue("c", conceptId).addValue("n", limit));
    }

    public List<Map<String, Object>> decisions(UUID userId, UUID conceptId, int limit) {
        return jdbc.queryForList("""
                SELECT decision, reason_text AS "reason", applied, student_overridden AS "studentOverridden", created_at AS "at"
                FROM adaptation_decisions WHERE user_id = :u AND concept_id = :c ORDER BY created_at DESC LIMIT :n""",
                new MapSqlParameterSource("u", userId).addValue("c", conceptId).addValue("n", limit));
    }

    /** Marks concepts that entered an active plan as UPCOMING (NOT_STARTED only), with an event each. */
    public int markPlanned(UUID userId, List<UUID> conceptIds, String domain) {
        if (conceptIds.isEmpty()) {
            return 0;
        }
        var p = new MapSqlParameterSource("u", userId).addValue("ids", conceptIds).addValue("d", domain);
        jdbc.update("""
                INSERT INTO concept_mastery (user_id, concept_id, domain) SELECT :u, c.id, c.domain FROM concepts c
                WHERE c.id IN (:ids) AND c.domain = :d ON CONFLICT DO NOTHING""", p);
        return jdbc.update("""
                WITH changed AS (UPDATE concept_mastery SET state = 'UPCOMING', version = version + 1, updated_at = now()
                    WHERE user_id = :u AND concept_id IN (:ids) AND state = 'NOT_STARTED' RETURNING concept_id, mastery_score)
                INSERT INTO mastery_events (user_id, concept_id, event_type, score_before, score_after, state_before, state_after, explanation)
                SELECT :u, concept_id, 'STATE_CHANGE', mastery_score, mastery_score, 'NOT_STARTED', 'UPCOMING', 'This topic is in your plan.'
                FROM changed""", p);
    }

    private static MasteryRow map(ResultSet rs) throws SQLException {
        MasteryRow m = new MasteryRow();
        m.exists = true;
        m.userId = rs.getObject("user_id", UUID.class);
        m.conceptId = rs.getObject("concept_id", UUID.class);
        m.domain = rs.getString("domain");
        m.state = MasteryState.of(rs.getString("state"));
        m.score = rs.getDouble("mastery_score");
        m.graded = rs.getInt("graded_attempts");
        Array types = rs.getArray("question_types_seen");
        m.typesSeen = types == null ? new LinkedHashSet<>() : new LinkedHashSet<>(Arrays.asList((String[]) types.getArray()));
        m.applicationSuccesses = rs.getInt("application_successes");
        m.applicationMisses = rs.getInt("application_misses");
        m.newQuestionSuccesses = rs.getInt("new_question_successes");
        m.evidenceDays = rs.getInt("evidence_days");
        m.lastEvidenceAt = inst(rs, "last_evidence_at");
        m.demonstratedAt = inst(rs, "demonstrated_at");
        m.masteredAt = inst(rs, "mastered_at");
        m.nextReviewAt = inst(rs, "next_review_at");
        m.retentionPassedAt = inst(rs, "retention_passed_at");
        m.reviewIntervalDays = (Integer) rs.getObject("review_interval_days");
        m.consecutiveCorrect = rs.getInt("consecutive_correct");
        m.consecutiveIncorrect = rs.getInt("consecutive_incorrect");
        m.lastErrorCategory = rs.getString("last_error_category");
        m.paceLevel = rs.getInt("pace_level");
        m.paceOverride = (Integer) rs.getObject("student_pace_override");
        m.difficultyPreference = rs.getString("difficulty_preference");
        m.explanationStyle = rs.getString("explanation_style");
        m.version = rs.getInt("version");
        return m;
    }

    private static Instant inst(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toInstant();
    }

    private static Timestamp ts(Instant i) {
        return i == null ? null : Timestamp.from(i);
    }
}
