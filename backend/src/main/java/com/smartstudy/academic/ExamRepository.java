package com.smartstudy.academic;

import com.smartstudy.academic.ExamDtos.PatternSection;
import com.smartstudy.common.jdbc.JsonbSupport;
import java.sql.Date;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;

/** Exams, their portions, calendar events and marks components. Every query is scoped to the owner. */
@Repository
public class ExamRepository {

    public record ExamRow(UUID id, UUID userId, String name, String examKind, UUID subjectId, String subjectName,
                          LocalDate examDate, LocalTime startTime, Integer durationMinutes, Integer totalMarks,
                          List<PatternSection> pattern, String verificationStatus, String status, boolean sample,
                          UUID sourceDocumentId, int version, java.time.Instant updatedAt) {}

    private static final TypeReference<List<PatternSection>> PATTERN = new TypeReference<>() {};

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonbSupport json;

    public ExamRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private ExamRow map(java.sql.ResultSet rs) throws java.sql.SQLException {
        Time t = rs.getTime("start_time");
        Integer dur = rs.getObject("duration_minutes", Integer.class);
        Integer marks = rs.getObject("total_marks", Integer.class);
        return new ExamRow(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getString("name"),
                rs.getString("exam_kind"), rs.getObject("subject_id", UUID.class), rs.getString("subject_name"),
                rs.getDate("exam_date").toLocalDate(), t == null ? null : t.toLocalTime(), dur, marks,
                json.read(rs, "pattern", PATTERN), rs.getString("verification_status"), rs.getString("status"),
                rs.getBoolean("is_sample"), rs.getObject("source_document_id", UUID.class), rs.getInt("version"),
                rs.getTimestamp("updated_at").toInstant());
    }

    private static final String SELECT = "SELECT e.*, s.name AS subject_name FROM exams e JOIN subjects s ON s.id = e.subject_id";

    public List<ExamRow> list(UUID userId, boolean includePast, LocalDate today) {
        return jdbc.query(SELECT + " WHERE e.user_id = :u AND (:all OR e.exam_date >= :today) ORDER BY e.exam_date, e.name",
                new MapSqlParameterSource("u", userId).addValue("all", includePast).addValue("today", Date.valueOf(today)),
                (rs, i) -> map(rs));
    }

    public Optional<ExamRow> find(UUID userId, UUID id) {
        return jdbc.query(SELECT + " WHERE e.id = :id AND e.user_id = :u", new MapSqlParameterSource("id", id).addValue("u", userId),
                (rs, i) -> map(rs)).stream().findFirst();
    }

    /** An exam that came from a (replaced) document, matched by subject and name. */
    public Optional<ExamRow> findFromDocument(UUID userId, UUID documentId, UUID subjectId, String name) {
        return jdbc.query(SELECT + " WHERE e.user_id = :u AND e.source_document_id = :d AND e.subject_id = :s AND lower(e.name) = lower(:n)",
                new MapSqlParameterSource("u", userId).addValue("d", documentId).addValue("s", subjectId).addValue("n", name.trim()),
                (rs, i) -> map(rs)).stream().findFirst();
    }

    /** Documents are private: an exam may only point at the student's own document. */
    public boolean documentOwnedBy(UUID userId, UUID documentId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM documents WHERE id = :d AND owner_user_id = :u)",
                new MapSqlParameterSource("u", userId).addValue("d", documentId), Boolean.class));
    }

    public UUID insert(UUID userId, UUID profileId, ExamDtos.ExamInput in, String verificationStatus, boolean sample) {
        return jdbc.queryForObject("""
                INSERT INTO exams (user_id, academic_profile_id, name, exam_kind, subject_id, exam_date, start_time,
                    duration_minutes, total_marks, pattern, source_document_id, verification_status, is_sample)
                VALUES (:u, :p, :name, :kind, :subject, :date, :time, :dur, :marks, :pattern, :doc, :vs, :sample) RETURNING id""",
                params(in).addValue("u", userId).addValue("p", profileId).addValue("vs", verificationStatus).addValue("sample", sample),
                UUID.class);
    }

    public int update(UUID userId, UUID id, int version, ExamDtos.ExamInput in) {
        return jdbc.update("""
                UPDATE exams SET name = :name, exam_kind = :kind, subject_id = :subject, exam_date = :date, start_time = :time,
                    duration_minutes = :dur, total_marks = :marks, pattern = :pattern, source_document_id = :doc,
                    version = version + 1, updated_at = now()
                WHERE id = :id AND user_id = :u AND version = :version""",
                params(in).addValue("u", userId).addValue("id", id).addValue("version", version));
    }

    public void setStatus(UUID userId, UUID id, String status) {
        jdbc.update("UPDATE exams SET status = :s, version = version + 1, updated_at = now() WHERE id = :id AND user_id = :u",
                new MapSqlParameterSource("s", status).addValue("id", id).addValue("u", userId));
    }

    public int delete(UUID userId, UUID id) {
        return jdbc.update("DELETE FROM exams WHERE id = :id AND user_id = :u", new MapSqlParameterSource("id", id).addValue("u", userId));
    }

    public void replacePortions(UUID examId, List<UUID> unitIds, List<UUID> topicIds) {
        jdbc.update("DELETE FROM exam_portions WHERE exam_id = :e", Map.of("e", examId));
        for (UUID u : unitIds) {
            jdbc.update("INSERT INTO exam_portions (exam_id, unit_id) VALUES (:e, :u)", new MapSqlParameterSource("e", examId).addValue("u", u));
        }
        for (UUID c : topicIds) {
            jdbc.update("INSERT INTO exam_portions (exam_id, concept_id) VALUES (:e, :c)", new MapSqlParameterSource("e", examId).addValue("c", c));
        }
    }

    public ExamDtos.Portions portions(UUID examId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT p.unit_id, p.concept_id, coalesce('Unit ' || u.number || ': ' || u.title, c.title) AS label
                FROM exam_portions p LEFT JOIN units u ON u.id = p.unit_id LEFT JOIN concepts c ON c.id = p.concept_id
                WHERE p.exam_id = :e ORDER BY u.number NULLS LAST, c.title""", Map.of("e", examId));
        return new ExamDtos.Portions(
                rows.stream().map(r -> (UUID) r.get("unit_id")).filter(java.util.Objects::nonNull).toList(),
                rows.stream().map(r -> (UUID) r.get("concept_id")).filter(java.util.Objects::nonNull).toList(),
                rows.stream().map(r -> (String) r.get("label")).toList());
    }

    /** Units and topics of a subject (to validate that portions belong to the exam's subject). */
    public List<UUID> unitIdsOfSubject(UUID subjectId) {
        return jdbc.queryForList("SELECT id FROM units WHERE subject_id = :s", Map.of("s", subjectId), UUID.class);
    }

    public List<UUID> topicIdsOfSubject(UUID subjectId) {
        return jdbc.queryForList("SELECT c.id FROM concepts c JOIN units u ON u.id = c.unit_id WHERE u.subject_id = :s",
                Map.of("s", subjectId), UUID.class);
    }

    private MapSqlParameterSource params(ExamDtos.ExamInput in) {
        return new MapSqlParameterSource().addValue("name", in.name().trim()).addValue("kind", in.examKind())
                .addValue("subject", in.subjectId()).addValue("date", Date.valueOf(in.examDate()))
                .addValue("time", in.startTime() == null ? null : Time.valueOf(in.startTime()))
                .addValue("dur", in.durationMinutes()).addValue("marks", in.totalMarks())
                .addValue("pattern", in.pattern() == null || in.pattern().isEmpty() ? null : json.toJsonb(in.pattern()))
                .addValue("doc", in.sourceDocumentId());
    }
}
