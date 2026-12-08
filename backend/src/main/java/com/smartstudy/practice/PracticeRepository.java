package com.smartstudy.practice;

import com.smartstudy.common.jdbc.JsonbSupport;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;

/** Practice sessions, attempts and answer drafts. Every query is scoped to the signed-in student. */
@Repository
public class PracticeRepository {

    public record Session(UUID id, UUID userId, String domain, String type, UUID examId, UUID conceptId, UUID subjectId, List<UUID> questionIds,
                          Integer timeLimitMinutes, String status, Instant startedAt, Instant completedAt, Double score, Double maxScore) {}

    public record Attempt(UUID id, UUID sessionId, UUID questionId, JsonNode response, Boolean correct, double score, double maxScore, int hintsUsed,
                          boolean solutionViewed, Integer timeSpentMs, String errorCategory, JsonNode feedback, String feedbackSource,
                          boolean aiEstimate, boolean submitted) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonbSupport json;

    public PracticeRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private Session session(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.sql.Array arr = rs.getArray("question_ids");
        List<UUID> ids = arr == null ? List.of() : List.of((UUID[]) arr.getArray());
        return new Session(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getString("domain"), rs.getString("session_type"),
                rs.getObject("exam_id", UUID.class), rs.getObject("concept_id", UUID.class), rs.getObject("subject_id", UUID.class), ids,
                rs.getObject("time_limit_minutes", Integer.class), rs.getString("status"), rs.getTimestamp("started_at").toInstant(),
                rs.getTimestamp("completed_at") == null ? null : rs.getTimestamp("completed_at").toInstant(),
                rs.getObject("score") == null ? null : rs.getDouble("score"), rs.getObject("max_score") == null ? null : rs.getDouble("max_score"));
    }

    private Attempt attempt(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Attempt(rs.getObject("id", UUID.class), rs.getObject("session_id", UUID.class), rs.getObject("question_id", UUID.class),
                json.read(rs, "response", JsonNode.class), rs.getObject("is_correct", Boolean.class), rs.getDouble("score"), rs.getDouble("max_score"),
                rs.getInt("hints_used"), rs.getBoolean("solution_viewed"), rs.getObject("time_spent_ms", Integer.class), rs.getString("error_category"),
                json.read(rs, "feedback", JsonNode.class), rs.getString("feedback_source"), rs.getBoolean("ai_estimate"), rs.getBoolean("submitted"));
    }

    public UUID insertSession(UUID userId, String domain, String type, UUID examId, UUID conceptId, UUID subjectId, List<UUID> questionIds,
                              Integer limitMinutes) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO practice_sessions (id, user_id, domain, session_type, exam_id, concept_id, subject_id, question_ids, time_limit_minutes)
                VALUES (:id, :u, :d, :t, :e, :c, :s, :q, :lim)""",
                new MapSqlParameterSource().addValue("id", id).addValue("u", userId).addValue("d", domain).addValue("t", type).addValue("e", examId)
                        .addValue("c", conceptId).addValue("s", subjectId).addValue("q", questionIds.toArray(UUID[]::new), java.sql.Types.ARRAY)
                        .addValue("lim", limitMinutes));
        return id;
    }

    public Optional<Session> session(UUID userId, UUID id) {
        return jdbc.query("SELECT * FROM practice_sessions WHERE id = :id AND user_id = :u", Map.of("id", id, "u", userId), (rs, i) -> session(rs))
                .stream().findFirst();
    }

    public List<Session> recent(UUID userId, int limit) {
        return jdbc.query("SELECT * FROM practice_sessions WHERE user_id = :u ORDER BY started_at DESC LIMIT :n", Map.of("u", userId, "n", limit),
                (rs, i) -> session(rs));
    }

    public List<Session> activeFor(UUID userId, UUID conceptId) {
        return jdbc.query("SELECT * FROM practice_sessions WHERE user_id = :u AND status = 'ACTIVE' AND concept_id = :c ORDER BY started_at DESC",
                Map.of("u", userId, "c", conceptId), (rs, i) -> session(rs));
    }

    public void completeSession(UUID id, String status, double score, double max) {
        jdbc.update("UPDATE practice_sessions SET status = :st, completed_at = now(), score = :s, max_score = :m WHERE id = :id",
                Map.of("id", id, "st", status, "s", score, "m", max));
    }

    public List<Attempt> attempts(UUID userId, UUID sessionId) {
        return jdbc.query("SELECT * FROM attempts WHERE session_id = :s AND user_id = :u ORDER BY created_at", Map.of("s", sessionId, "u", userId),
                (rs, i) -> attempt(rs));
    }

    public Optional<Attempt> attempt(UUID userId, UUID sessionId, UUID questionId) {
        return jdbc.query("SELECT * FROM attempts WHERE session_id = :s AND question_id = :q AND user_id = :u",
                Map.of("s", sessionId, "q", questionId, "u", userId), (rs, i) -> attempt(rs)).stream().findFirst();
    }

    /** Makes sure an (unsubmitted) attempt row exists so hints and solution views can be counted before the answer. */
    public void ensureAttempt(UUID userId, UUID sessionId, UUID questionId, double marks) {
        jdbc.update("""
                INSERT INTO attempts (user_id, session_id, question_id, max_score) VALUES (:u, :s, :q, :m)
                ON CONFLICT (session_id, question_id) DO NOTHING""", Map.of("u", userId, "s", sessionId, "q", questionId, "m", marks));
    }

    public int addHint(UUID userId, UUID sessionId, UUID questionId) {
        return jdbc.queryForObject("""
                UPDATE attempts SET hints_used = hints_used + 1, updated_at = now() WHERE session_id = :s AND question_id = :q AND user_id = :u
                RETURNING hints_used""", Map.of("u", userId, "s", sessionId, "q", questionId), Integer.class);
    }

    public void markSolutionViewed(UUID userId, UUID sessionId, UUID questionId) {
        jdbc.update("UPDATE attempts SET solution_viewed = true, updated_at = now() WHERE session_id = :s AND question_id = :q AND user_id = :u",
                Map.of("u", userId, "s", sessionId, "q", questionId));
    }

    /** Stores a graded (or, with {@code submitted=false}, a pending self-evaluation) answer. */
    public void saveResult(UUID userId, UUID sessionId, UUID questionId, JsonNode response, Boolean correct, double score, double max,
                           Integer timeMs, String category, Object feedback, String source, boolean aiEstimate, boolean submitted) {
        jdbc.update("""
                UPDATE attempts SET response = :r, is_correct = :c, score = :s, max_score = :m, time_spent_ms = :t, error_category = :cat,
                  feedback = :f, feedback_source = :src, ai_estimate = :ai, submitted = :sub, updated_at = now()
                WHERE session_id = :sid AND question_id = :q AND user_id = :u""",
                new MapSqlParameterSource().addValue("r", json.toJsonb(response)).addValue("c", correct).addValue("s", score).addValue("m", max)
                        .addValue("t", timeMs).addValue("cat", category).addValue("f", json.toJsonb(feedback)).addValue("src", source)
                        .addValue("ai", aiEstimate).addValue("sub", submitted).addValue("sid", sessionId).addValue("q", questionId).addValue("u", userId));
    }

    public Optional<UUID> attemptId(UUID userId, UUID sessionId, UUID questionId) {
        return jdbc.queryForList("SELECT id FROM attempts WHERE session_id = :s AND question_id = :q AND user_id = :u",
                Map.of("s", sessionId, "q", questionId, "u", userId), UUID.class).stream().findFirst();
    }

    /** Was this question answered correctly at least {@code days} days ago, with no wrong answer since? Used to spot FORGOTTEN. */
    public boolean answeredCorrectlyBefore(UUID userId, UUID questionId, UUID exceptSession, int days) {
        Boolean b = jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM attempts WHERE user_id = :u AND question_id = :q AND session_id <> :s AND submitted AND is_correct
                               AND created_at < now() - make_interval(days => :d))""",
                Map.of("u", userId, "q", questionId, "s", exceptSession, "d", days), Boolean.class);
        return Boolean.TRUE.equals(b);
    }

    /** Share of correct submitted answers over the last {@code n} attempts on a concept (empty when never practised). */
    public Optional<Double> recentAccuracy(UUID userId, UUID conceptId, int n) {
        return jdbc.query("""
                SELECT avg(CASE WHEN is_correct THEN 1.0 ELSE 0.0 END) FROM (
                  SELECT a.is_correct FROM attempts a JOIN questions q ON q.id = a.question_id
                  WHERE a.user_id = :u AND a.submitted AND (q.primary_concept_id = :c OR EXISTS (SELECT 1 FROM question_concepts qc WHERE qc.question_id = q.id AND qc.concept_id = :c))
                  ORDER BY a.created_at DESC LIMIT :n) x""", Map.of("u", userId, "c", conceptId, "n", n),
                (rs, i) -> rs.getObject(1) == null ? null : rs.getDouble(1)).stream().filter(java.util.Objects::nonNull).findFirst();
    }

    // ------------------------------------------------------------------ drafts

    public Optional<String> draft(UUID userId, UUID questionId) {
        return jdbc.queryForList("SELECT content FROM answer_drafts WHERE user_id = :u AND question_id = :q", Map.of("u", userId, "q", questionId),
                String.class).stream().findFirst();
    }

    public void saveDraft(UUID userId, UUID questionId, String content) {
        jdbc.update("""
                INSERT INTO answer_drafts (user_id, question_id, content) VALUES (:u, :q, :c)
                ON CONFLICT (user_id, question_id) DO UPDATE SET content = :c, updated_at = now()""",
                Map.of("u", userId, "q", questionId, "c", content));
    }

    public void deleteDraft(UUID userId, UUID questionId) {
        jdbc.update("DELETE FROM answer_drafts WHERE user_id = :u AND question_id = :q", Map.of("u", userId, "q", questionId));
    }

    /** −1 / 0 / +1 from the student's difficulty preference, or else from their pace choice for the concept. */
    public int difficultyShift(UUID userId, UUID conceptId) {
        List<Integer> v = jdbc.query("""
                SELECT CASE WHEN difficulty_preference = 'EASIER' THEN -1 WHEN difficulty_preference = 'HARDER' THEN 1
                            ELSE coalesce(sign(student_pace_override), 0) END
                FROM concept_mastery WHERE user_id = :u AND concept_id = :c""", Map.of("u", userId, "c", conceptId), (rs, i) -> rs.getInt(1));
        return v.isEmpty() ? 0 : v.getFirst();
    }
}
