package com.smartstudy.document;

import com.smartstudy.common.jdbc.BaseJdbcRepository;
import com.smartstudy.common.jdbc.JsonbSupport;
import com.smartstudy.document.DocumentDtos.Draft;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;

@Repository
public class ExtractionJobRepository extends BaseJdbcRepository<ExtractionJobRepository.JobRow, UUID> {

    public record JobRow(UUID id, UUID documentId, UUID userId, String status, String method, String sourceText, Draft draft,
                         List<String> notes, String errorCode, String errorMessage, int version, Instant updatedAt) {

        public boolean active() {
            return List.of("QUEUED", "EXTRACTING_TEXT", "AI_STRUCTURING", "AWAITING_CONFIRMATION").contains(status);
        }
    }

    private final JsonbSupport json;

    public ExtractionJobRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        super(jdbc, (rs, i) -> new JobRow(uuid(rs, "id"), uuid(rs, "document_id"), uuid(rs, "user_id"), rs.getString("status"),
                rs.getString("method"), rs.getString("extracted_text_excerpt"), json.read(rs, "extracted_json", Draft.class),
                json.read(rs, "confidence_notes", new TypeReference<List<String>>() {}), rs.getString("error_code"),
                rs.getString("error_message"), rs.getInt("version"), instant(rs, "updated_at")));
        this.json = json;
    }

    public Optional<JobRow> latest(UUID userId, UUID documentId) {
        return queryOne("""
                SELECT * FROM extraction_jobs WHERE document_id = :d AND user_id = :u ORDER BY created_at DESC LIMIT 1""",
                Map.of("d", documentId, "u", userId));
    }

    public Optional<JobRow> find(UUID id) {
        return queryOne("SELECT * FROM extraction_jobs WHERE id = :id", Map.of("id", id));
    }

    public UUID insert(UUID userId, UUID documentId, String method) {
        return jdbc.queryForObject("""
                INSERT INTO extraction_jobs (document_id, user_id, method) VALUES (:d, :u, :m) RETURNING id""",
                new MapSqlParameterSource("d", documentId).addValue("u", userId).addValue("m", method), UUID.class);
    }

    public void markStarted(UUID id) {
        jdbc.update("""
                UPDATE extraction_jobs SET status = 'EXTRACTING_TEXT', started_at = now(), updated_at = now(), version = version + 1
                WHERE id = :id AND status = 'QUEUED'""", Map.of("id", id));
    }

    public void markStructuring(UUID id) {
        jdbc.update("UPDATE extraction_jobs SET status = 'AI_STRUCTURING', updated_at = now(), version = version + 1 WHERE id = :id",
                Map.of("id", id));
    }

    public void markAwaiting(UUID id, String sourceText, Draft draft, List<String> notes) {
        jdbc.update("""
                UPDATE extraction_jobs SET status = 'AWAITING_CONFIRMATION', extracted_text_excerpt = :t, extracted_json = :j,
                    confidence_notes = :n, finished_at = now(), updated_at = now(), version = version + 1
                WHERE id = :id""",
                new MapSqlParameterSource("id", id).addValue("t", sourceText).addValue("j", json.toJsonb(draft))
                        .addValue("n", json.toJsonb(notes)));
    }

    public void markFailed(UUID id, String code, String message) {
        jdbc.update("""
                UPDATE extraction_jobs SET status = 'FAILED', error_code = :c, error_message = :m, finished_at = now(),
                    updated_at = now(), version = version + 1 WHERE id = :id""",
                new MapSqlParameterSource("id", id).addValue("c", code).addValue("m", message));
    }

    /** Saves the student's edits; 0 rows means someone else saved first (version mismatch) or the job moved on. */
    public int saveDraft(UUID userId, UUID id, int version, Draft draft) {
        return jdbc.update("""
                UPDATE extraction_jobs SET extracted_json = :j, updated_at = now(), version = version + 1
                WHERE id = :id AND user_id = :u AND version = :v AND status = 'AWAITING_CONFIRMATION'""",
                new MapSqlParameterSource("id", id).addValue("u", userId).addValue("v", version).addValue("j", json.toJsonb(draft)));
    }

    public int finish(UUID userId, UUID id, int version, String status, String code) {
        return jdbc.update("""
                UPDATE extraction_jobs SET status = :s, error_code = :c, updated_at = now(), version = version + 1
                WHERE id = :id AND user_id = :u AND version = :v AND status = 'AWAITING_CONFIRMATION'""",
                new MapSqlParameterSource("id", id).addValue("u", userId).addValue("v", version).addValue("s", status)
                        .addValue("c", code));
    }
}
