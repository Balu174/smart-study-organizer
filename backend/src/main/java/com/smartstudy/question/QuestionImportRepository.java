package com.smartstudy.question;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Writes previous-year questions confirmed from an uploaded paper (always private to the student). */
@Repository
public class QuestionImportRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public QuestionImportRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public UUID insertPreviousYear(UUID ownerId, UUID subjectId, UUID unitId, UUID sourceDocumentId, String questionType,
                                   String stem, BigDecimal marks, int examYear, String examSession, boolean sample) {
        return jdbc.queryForObject("""
                INSERT INTO questions (origin, owner_user_id, visibility, domain, subject_id, unit_id, question_type, marks,
                    exam_year, exam_session, source_document_id, stem_md, is_sample)
                VALUES ('PREVIOUS_YEAR', :u, 'PRIVATE', 'ACADEMIC', :s, :unit, :type, :marks, :year, :session, :doc, :stem, :sample)
                RETURNING id""",
                new MapSqlParameterSource("u", ownerId).addValue("s", subjectId).addValue("unit", unitId)
                        .addValue("type", questionType).addValue("marks", marks).addValue("year", examYear)
                        .addValue("session", examSession == null || examSession.isBlank() ? null : examSession.trim())
                        .addValue("doc", sourceDocumentId).addValue("stem", stem.trim()).addValue("sample", sample),
                UUID.class);
    }
}
