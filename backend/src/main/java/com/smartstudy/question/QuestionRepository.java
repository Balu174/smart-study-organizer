package com.smartstudy.question;

import com.smartstudy.common.jdbc.SqlBuilder;
import com.smartstudy.question.PatternCounter.Pyq;
import com.smartstudy.question.QuestionDtos.ConceptRef;
import com.smartstudy.question.QuestionDtos.QuestionInput;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** The question bank. A student sees their own questions plus curated ones; only their own can change. */
@Repository
public class QuestionRepository {

    public record Row(UUID id, String origin, UUID ownerUserId, boolean sample, String domain, UUID subjectId, String subjectName,
                      UUID unitId, Integer unitNumber, String unitTitle, String questionType, BigDecimal marks, Integer examYear,
                      String examSession, String stem, String modelAnswer, Integer difficulty, UUID sourceDocumentId,
                      String sourceDocumentName, int version, Instant createdAt) {}

    public record Filter(UUID subjectId, UUID unitId, UUID conceptId, BigDecimal marks, String type, Integer year, String origin,
                         String q) {}

    static final String VISIBLE = "(q.owner_user_id = :me OR q.visibility = 'PUBLIC_CURATED')";
    static final Set<String> SORTS = Set.of("q.created_at", "q.exam_year", "q.marks");

    private static final String SELECT = """
            SELECT q.*, s.name AS subject_name, u.number AS unit_number, u.title AS unit_title, d.original_filename AS document_name
            FROM questions q
            LEFT JOIN subjects s ON s.id = q.subject_id
            LEFT JOIN units u ON u.id = q.unit_id
            LEFT JOIN documents d ON d.id = q.source_document_id AND d.owner_user_id = :me
            WHERE\s""";

    private final NamedParameterJdbcTemplate jdbc;

    public QuestionRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Row row(ResultSet rs) throws SQLException {
        return new Row(rs.getObject("id", UUID.class), rs.getString("origin"), rs.getObject("owner_user_id", UUID.class),
                rs.getBoolean("is_sample"), rs.getString("domain"), rs.getObject("subject_id", UUID.class), rs.getString("subject_name"),
                rs.getObject("unit_id", UUID.class), rs.getObject("unit_number", Integer.class), rs.getString("unit_title"),
                rs.getString("question_type"), rs.getBigDecimal("marks"), rs.getObject("exam_year", Integer.class),
                rs.getString("exam_session"), rs.getString("stem_md"), rs.getString("model_answer_md"),
                rs.getObject("difficulty", Integer.class), rs.getObject("source_document_id", UUID.class),
                rs.getString("document_name"), rs.getInt("version"), rs.getTimestamp("created_at").toInstant());
    }

    private static SqlBuilder filtered(UUID me, Filter f) {
        return new SqlBuilder(SELECT + VISIBLE)
                .andAlways("true", "me", me)
                .and("q.subject_id = :subject", "subject", f.subjectId())
                .and("q.unit_id = :unit", "unit", f.unitId())
                .and("(q.primary_concept_id = :concept OR EXISTS (SELECT 1 FROM question_concepts qc WHERE qc.question_id = q.id AND qc.concept_id = :concept))",
                        "concept", f.conceptId())
                .and("q.marks = :marks", "marks", f.marks())
                .and("q.question_type = :type", "type", f.type())
                .and("q.exam_year = :year", "year", f.year())
                .and("q.origin = :origin", "origin", f.origin())
                .and("q.stem_md ILIKE '%' || :q || '%'", "q", f.q());
    }

    public List<Row> page(UUID me, Filter f, String sort, int page, int size) {
        SqlBuilder b = filtered(me, f).orderBy(sort, SORTS, "q.created_at DESC").page(page, size);
        return jdbc.query(b.sql(), b.params(), (rs, i) -> row(rs));
    }

    public long count(UUID me, Filter f) {
        SqlBuilder b = filtered(me, f);
        Long n = jdbc.queryForObject(b.countSql(), b.params(), Long.class);
        return n == null ? 0 : n;
    }

    public Optional<Row> visible(UUID me, UUID id) {
        return jdbc.query(SELECT + VISIBLE + " AND q.id = :id", Map.of("me", me, "id", id), (rs, i) -> row(rs)).stream().findFirst();
    }

    /** Linked topics per question (the primary concept plus any confirmed tags). */
    public Map<UUID, List<ConceptRef>> concepts(List<UUID> questionIds) {
        Map<UUID, List<ConceptRef>> out = new HashMap<>();
        if (questionIds.isEmpty()) {
            return out;
        }
        jdbc.query("""
                SELECT x.question_id, c.id, c.title FROM (
                    SELECT id AS question_id, primary_concept_id AS concept_id, 0 AS ord FROM questions
                    WHERE id IN (:ids) AND primary_concept_id IS NOT NULL
                    UNION
                    SELECT question_id, concept_id, 1 FROM question_concepts WHERE question_id IN (:ids) AND confirmed
                ) x JOIN concepts c ON c.id = x.concept_id ORDER BY x.ord, c.title""", Map.of("ids", questionIds),
                rs -> {
                    List<ConceptRef> list = out.computeIfAbsent(rs.getObject(1, UUID.class), k -> new ArrayList<>());
                    ConceptRef ref = new ConceptRef(rs.getObject(2, UUID.class), rs.getString(3));
                    if (!list.contains(ref)) {
                        list.add(ref);
                    }
                });
        return out;
    }

    private static MapSqlParameterSource params(UUID me, QuestionInput in, UUID primaryConcept) {
        return new MapSqlParameterSource("me", me).addValue("origin", in.origin()).addValue("s", in.subjectId())
                .addValue("unit", in.unitId()).addValue("c", primaryConcept).addValue("type", in.questionType())
                .addValue("marks", in.marks()).addValue("year", "PREVIOUS_YEAR".equals(in.origin()) ? in.examYear() : null)
                .addValue("session", "PREVIOUS_YEAR".equals(in.origin()) ? blankToNull(in.examSession()) : null)
                .addValue("stem", in.stem().trim()).addValue("answer", blankToNull(in.modelAnswer()))
                .addValue("difficulty", in.difficulty());
    }

    public UUID insert(UUID me, QuestionInput in, UUID primaryConcept) {
        return jdbc.queryForObject("""
                INSERT INTO questions (origin, owner_user_id, visibility, domain, subject_id, unit_id, primary_concept_id, question_type,
                    marks, exam_year, exam_session, stem_md, model_answer_md, difficulty, verified)
                VALUES (:origin, :me, 'PRIVATE', 'ACADEMIC', :s, :unit, :c, :type, :marks, :year, :session, :stem, :answer, :difficulty, true)
                RETURNING id""", params(me, in, primaryConcept), UUID.class);
    }

    /** Optimistic locking: 0 rows means the version was stale (or the question isn't the caller's). */
    public int update(UUID me, UUID id, int version, QuestionInput in, UUID primaryConcept) {
        return jdbc.update("""
                UPDATE questions SET origin = :origin, subject_id = :s, unit_id = :unit, primary_concept_id = :c,
                    question_type = :type, marks = :marks, exam_year = :year, exam_session = :session, stem_md = :stem,
                    model_answer_md = :answer, difficulty = :difficulty, version = version + 1, updated_at = now()
                WHERE id = :id AND owner_user_id = :me AND version = :v""",
                params(me, in, primaryConcept).addValue("id", id).addValue("v", version));
    }

    public void replaceConcepts(UUID questionId, List<UUID> conceptIds) {
        jdbc.update("DELETE FROM question_concepts WHERE question_id = :q", Map.of("q", questionId));
        for (UUID c : conceptIds) {
            jdbc.update("""
                    INSERT INTO question_concepts (question_id, concept_id, confirmed) VALUES (:q, :c, true) ON CONFLICT DO NOTHING""",
                    Map.of("q", questionId, "c", c));
        }
    }

    public int delete(UUID me, UUID id) {
        return jdbc.update("DELETE FROM questions WHERE id = :id AND owner_user_id = :me", Map.of("id", id, "me", me));
    }

    /** Previous-year questions of a subject that the student can see, for pattern counting. */
    public List<Pyq> pyqs(UUID me, UUID subjectId) {
        List<Pyq> out = new ArrayList<>();
        Map<UUID, List<UUID>> tags = new HashMap<>();
        jdbc.query("""
                SELECT qc.question_id, qc.concept_id FROM question_concepts qc JOIN questions q ON q.id = qc.question_id
                WHERE q.subject_id = :s AND q.origin = 'PREVIOUS_YEAR' AND qc.confirmed AND\s""" + VISIBLE,
                Map.of("s", subjectId, "me", me),
                rs -> {
                    tags.computeIfAbsent(rs.getObject(1, UUID.class), k -> new ArrayList<>()).add(rs.getObject(2, UUID.class));
                });
        jdbc.query("SELECT q.* FROM questions q WHERE q.subject_id = :s AND q.origin = 'PREVIOUS_YEAR' AND " + VISIBLE,
                Map.of("s", subjectId, "me", me),
                rs -> {
                    UUID id = rs.getObject("id", UUID.class);
                    List<UUID> concepts = new ArrayList<>(tags.getOrDefault(id, List.of()));
                    UUID primary = rs.getObject("primary_concept_id", UUID.class);
                    if (primary != null && !concepts.contains(primary)) {
                        concepts.add(primary);
                    }
                    out.add(new Pyq(rs.getInt("exam_year"), rs.getString("exam_session"), rs.getObject("unit_id", UUID.class), concepts,
                            rs.getBigDecimal("marks")));
                });
        return out;
    }

    public Map<UUID, String> unitLabels(UUID subjectId) {
        Map<UUID, String> out = new HashMap<>();
        jdbc.query("SELECT id, number, title FROM units WHERE subject_id = :s", Map.of("s", subjectId),
                rs -> {
                    out.put(rs.getObject(1, UUID.class), "Unit " + rs.getInt(2) + " — " + rs.getString(3));
                });
        return out;
    }

    public Map<UUID, String> topicLabels(UUID subjectId) {
        Map<UUID, String> out = new HashMap<>();
        jdbc.query("SELECT c.id, c.title FROM concepts c JOIN units u ON u.id = c.unit_id WHERE u.subject_id = :s",
                Map.of("s", subjectId),
                rs -> {
                    out.put(rs.getObject(1, UUID.class), rs.getString(2));
                });
        return out;
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
