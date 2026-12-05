package com.smartstudy.academic;

import com.smartstudy.academic.ExamDtos.CalendarItem;
import com.smartstudy.academic.ExamDtos.MarksComponentDto;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CalendarRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public CalendarRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Events and exams overlapping [from, to], for one student only. */
    public List<CalendarItem> between(UUID userId, LocalDate from, LocalDate to) {
        var p = new MapSqlParameterSource("u", userId).addValue("from", Date.valueOf(from)).addValue("to", Date.valueOf(to));
        List<CalendarItem> events = jdbc.query("""
                SELECT e.*, s.name AS subject_name, d.original_filename FROM academic_events e
                LEFT JOIN subjects s ON s.id = e.subject_id LEFT JOIN documents d ON d.id = e.source_document_id
                WHERE e.user_id = :u AND e.start_date <= :to AND coalesce(e.end_date, e.start_date) >= :from""", p,
                (rs, i) -> new CalendarItem(rs.getObject("id", UUID.class), "EVENT", rs.getString("event_type"),
                        rs.getString("title"), rs.getDate("start_date").toLocalDate(),
                        rs.getDate("end_date") == null ? null : rs.getDate("end_date").toLocalDate(),
                        rs.getObject("subject_id", UUID.class), rs.getString("subject_name"), rs.getString("verification_status"),
                        source(rs.getString("original_filename"), rs.getBoolean("is_sample")), rs.getBoolean("is_sample"), null,
                        rs.getString("notes"), rs.getInt("version")));
        List<CalendarItem> exams = jdbc.query("""
                SELECT e.*, s.name AS subject_name, d.original_filename FROM exams e
                JOIN subjects s ON s.id = e.subject_id LEFT JOIN documents d ON d.id = e.source_document_id
                WHERE e.user_id = :u AND e.exam_date BETWEEN :from AND :to AND e.status <> 'CANCELLED'""", p,
                (rs, i) -> new CalendarItem(rs.getObject("id", UUID.class), "EXAM",
                        "SEMESTER_END".equals(rs.getString("exam_kind")) ? "SEMESTER_EXAM" : "INTERNAL_EXAM",
                        rs.getString("name") + " — " + rs.getString("subject_name"), rs.getDate("exam_date").toLocalDate(), null,
                        rs.getObject("subject_id", UUID.class), rs.getString("subject_name"), rs.getString("verification_status"),
                        source(rs.getString("original_filename"), rs.getBoolean("is_sample")), rs.getBoolean("is_sample"),
                        rs.getObject("id", UUID.class), null, rs.getInt("version")));
        return java.util.stream.Stream.concat(events.stream(), exams.stream())
                .sorted(java.util.Comparator.comparing(CalendarItem::startDate).thenComparing(CalendarItem::title)).toList();
    }

    private static String source(String filename, boolean sample) {
        if (sample) {
            return "SAMPLE DATA — not a real curriculum";
        }
        return filename == null ? "Added by you" : "From your document " + filename;
    }

    public UUID insertEvent(UUID userId, UUID profileId, ExamDtos.EventInput in, UUID sourceDocumentId, boolean sample) {
        return jdbc.queryForObject("""
                INSERT INTO academic_events (user_id, academic_profile_id, event_type, title, start_date, end_date, subject_id,
                    source_document_id, notes, is_sample)
                VALUES (:u, :p, :type, :title, :start, :end, :subject, :doc, :notes, :sample) RETURNING id""",
                eventParams(in).addValue("u", userId).addValue("p", profileId).addValue("doc", sourceDocumentId)
                        .addValue("sample", sample), UUID.class);
    }

    public int updateEvent(UUID userId, UUID id, int version, ExamDtos.EventInput in) {
        return jdbc.update("""
                UPDATE academic_events SET event_type = :type, title = :title, start_date = :start, end_date = :end,
                    subject_id = :subject, notes = :notes, version = version + 1, updated_at = now()
                WHERE id = :id AND user_id = :u AND version = :version""",
                eventParams(in).addValue("u", userId).addValue("id", id).addValue("version", version));
    }

    public int deleteEvent(UUID userId, UUID id) {
        return jdbc.update("DELETE FROM academic_events WHERE id = :id AND user_id = :u",
                new MapSqlParameterSource("id", id).addValue("u", userId));
    }

    /** Removes events that came from a document which has been replaced by a newer version. */
    public int deleteEventsFromDocument(UUID userId, UUID documentId) {
        return jdbc.update("DELETE FROM academic_events WHERE user_id = :u AND source_document_id = :d",
                new MapSqlParameterSource("u", userId).addValue("d", documentId));
    }

    public boolean eventExists(UUID userId, UUID id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM academic_events WHERE id = :id AND user_id = :u)",
                new MapSqlParameterSource("id", id).addValue("u", userId), Boolean.class));
    }

    public List<MarksComponentDto> marks(UUID userId, UUID subjectId) {
        return jdbc.query("""
                SELECT * FROM marks_components WHERE user_id = :u AND subject_id = :s ORDER BY
                    array_position(ARRAY['INTERNAL_1','INTERNAL_2','ASSIGNMENT','PRACTICAL','SEMESTER_END','OTHER'], component), label""",
                new MapSqlParameterSource("u", userId).addValue("s", subjectId),
                (rs, i) -> new MarksComponentDto(rs.getObject("id", UUID.class), rs.getString("component"), rs.getString("label"),
                        rs.getInt("max_marks"), rs.getBigDecimal("weight_percent"), rs.getString("verification_status"),
                        rs.getBoolean("is_sample")));
    }

    public void replaceMarks(UUID userId, UUID subjectId, List<ExamDtos.MarksComponentInput> components, UUID sourceDocumentId,
                             boolean sample) {
        jdbc.update("DELETE FROM marks_components WHERE user_id = :u AND subject_id = :s", Map.of("u", userId, "s", subjectId));
        for (var c : components) {
            jdbc.update("""
                    INSERT INTO marks_components (user_id, subject_id, component, label, max_marks, weight_percent, source_document_id, is_sample)
                    VALUES (:u, :s, :c, :l, :m, :w, :doc, :sample)""",
                    new MapSqlParameterSource("u", userId).addValue("s", subjectId).addValue("c", c.component())
                            .addValue("l", c.label() == null || c.label().isBlank() ? null : c.label().trim())
                            .addValue("m", c.maxMarks()).addValue("w", c.weightPercent()).addValue("doc", sourceDocumentId)
                            .addValue("sample", sample));
        }
    }

    private static MapSqlParameterSource eventParams(ExamDtos.EventInput in) {
        return new MapSqlParameterSource().addValue("type", in.eventType()).addValue("title", in.title().trim())
                .addValue("start", Date.valueOf(in.startDate()))
                .addValue("end", in.endDate() == null ? null : Date.valueOf(in.endDate()))
                .addValue("subject", in.subjectId())
                .addValue("notes", in.notes() == null || in.notes().isBlank() ? null : in.notes().trim());
    }
}
