package com.smartstudy.document;

import com.smartstudy.common.jdbc.BaseJdbcRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Documents are always private: every query is scoped to the owner. */
@Repository
public class DocumentRepository extends BaseJdbcRepository<DocumentRepository.DocumentRow, UUID> {

    public record DocumentRow(UUID id, UUID ownerUserId, UUID academicProfileId, String docType, String originalFilename,
                              String storageKey, String mimeType, long sizeBytes, String sha256, String sourceDescription,
                              Integer semesterNo, String academicYear, UUID curriculumId, int version,
                              String verificationStatus, String visibility, UUID supersedesDocumentId, Integer pageCount,
                              Boolean textExtractable, String extractionStatus, Instant createdAt, Instant updatedAt) {}

    private static final String SELECT = """
            SELECT d.*, (SELECT j.status FROM extraction_jobs j WHERE j.document_id = d.id ORDER BY j.created_at DESC LIMIT 1)
                AS extraction_status
            FROM documents d
            """;

    public DocumentRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc, (rs, i) -> new DocumentRow(uuid(rs, "id"), uuid(rs, "owner_user_id"), uuid(rs, "academic_profile_id"),
                rs.getString("doc_type"), rs.getString("original_filename"), rs.getString("storage_key"),
                rs.getString("mime_type"), rs.getLong("size_bytes"), rs.getString("sha256"), rs.getString("source_description"),
                nullableInt(rs, "semester_no"), rs.getString("academic_year"), uuid(rs, "curriculum_id"), rs.getInt("version"),
                rs.getString("verification_status"), rs.getString("visibility"), uuid(rs, "supersedes_document_id"),
                nullableInt(rs, "page_count"), (Boolean) rs.getObject("text_extractable"), rs.getString("extraction_status"),
                instant(rs, "created_at"), instant(rs, "updated_at")));
    }

    public Optional<DocumentRow> find(UUID ownerId, UUID id) {
        return queryOne(SELECT + "WHERE d.id = :id AND d.owner_user_id = :u", Map.of("id", id, "u", ownerId));
    }

    public List<DocumentRow> list(UUID ownerId, String docType) {
        var p = new MapSqlParameterSource("u", ownerId).addValue("t", docType);
        return queryList(SELECT + "WHERE d.owner_user_id = :u AND (CAST(:t AS text) IS NULL OR d.doc_type = :t) "
                + "ORDER BY d.created_at DESC", p);
    }

    public Optional<DocumentRow> findBySha(UUID ownerId, String sha256) {
        return queryOne(SELECT + "WHERE d.owner_user_id = :u AND d.sha256 = :sha ORDER BY d.created_at LIMIT 1",
                Map.of("u", ownerId, "sha", sha256));
    }

    public record NewDocument(UUID ownerId, UUID profileId, String docType, String filename, String storageKey, String mimeType,
                              long size, String sha256, String sourceDescription, UUID institutionId, UUID universityId,
                              UUID programmeId, Integer semesterNo, UUID regulationId, String academicYear, UUID curriculumId,
                              int version, UUID supersedesId) {}

    public UUID insert(NewDocument d) {
        return jdbc.queryForObject("""
                INSERT INTO documents (owner_user_id, academic_profile_id, doc_type, original_filename, storage_key, mime_type,
                    size_bytes, sha256, source_description, institution_id, university_id, programme_id, semester_no,
                    regulation_id, academic_year, curriculum_id, version, supersedes_document_id)
                VALUES (:u, :p, :t, :f, :k, :m, :s, :sha, :src, :inst, :uni, :prog, :sem, :reg, :ay, :cur, :v, :sup)
                RETURNING id""",
                new MapSqlParameterSource("u", d.ownerId()).addValue("p", d.profileId()).addValue("t", d.docType())
                        .addValue("f", d.filename()).addValue("k", d.storageKey()).addValue("m", d.mimeType())
                        .addValue("s", d.size()).addValue("sha", d.sha256()).addValue("src", d.sourceDescription())
                        .addValue("inst", d.institutionId()).addValue("uni", d.universityId()).addValue("prog", d.programmeId())
                        .addValue("sem", d.semesterNo()).addValue("reg", d.regulationId()).addValue("ay", d.academicYear())
                        .addValue("cur", d.curriculumId()).addValue("v", d.version()).addValue("sup", d.supersedesId()),
                UUID.class);
    }

    public void markOutdated(UUID ownerId, UUID id) {
        jdbc.update("UPDATE documents SET verification_status = 'OUTDATED', updated_at = now() WHERE id = :id AND owner_user_id = :u",
                Map.of("id", id, "u", ownerId));
    }

    public void setTextInfo(UUID id, Integer pageCount, boolean extractable) {
        jdbc.update("UPDATE documents SET page_count = :p, text_extractable = :e, updated_at = now() WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("p", pageCount).addValue("e", extractable));
    }

    public void setCurriculum(UUID ownerId, UUID id, UUID curriculumId) {
        jdbc.update("UPDATE documents SET curriculum_id = :c, updated_at = now() WHERE id = :id AND owner_user_id = :u",
                new MapSqlParameterSource("id", id).addValue("u", ownerId).addValue("c", curriculumId));
    }

    public int delete(UUID ownerId, UUID id) {
        return jdbc.update("DELETE FROM documents WHERE id = :id AND owner_user_id = :u", Map.of("id", id, "u", ownerId));
    }
}
