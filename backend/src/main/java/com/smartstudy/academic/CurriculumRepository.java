package com.smartstudy.academic;

import com.smartstudy.common.jdbc.BaseJdbcRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CurriculumRepository extends BaseJdbcRepository<Curriculum, UUID> {

    private static final String SELECT = """
            SELECT c.*, r.code AS regulation_code FROM curricula c
            LEFT JOIN curriculum_regulations r ON r.id = c.regulation_id
            """;   // ends with a newline: the text blocks appended below lose their leading spaces

    public CurriculumRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc, (rs, i) -> new Curriculum(uuid(rs, "id"), uuid(rs, "institution_id"), uuid(rs, "university_id"),
                uuid(rs, "programme_id"), uuid(rs, "regulation_id"), rs.getString("regulation_code"), rs.getInt("semester_no"),
                rs.getString("academic_year"), rs.getInt("version"), rs.getString("verification_status"),
                rs.getString("visibility"), uuid(rs, "owner_user_id"), uuid(rs, "source_document_id"),
                rs.getInt("confirmations_count"), rs.getBoolean("is_sample"), instant(rs, "updated_at")));
    }

    public Optional<Curriculum> findById(UUID id) {
        return queryOne(SELECT + " WHERE c.id = :id", Map.of("id", id));
    }

    /**
     * A curriculum the student may read: their own, or one linked to one of their academic profiles
     * (which only happens through the matching rule).
     */
    public Optional<Curriculum> findReadable(UUID userId, UUID id) {
        return queryOne(SELECT + """
                 WHERE c.id = :id AND (c.owner_user_id = :userId OR EXISTS (
                    SELECT 1 FROM academic_profile_curricula apc JOIN academic_profiles ap ON ap.id = apc.academic_profile_id
                    WHERE apc.curriculum_id = c.id AND ap.user_id = :userId))""", Map.of("id", id, "userId", userId));
    }

    /** Candidates for the matching rule: same syllabus owner, programme, semester and year (regulation is checked in Java). */
    public List<Curriculum> candidates(UUID syllabusOwner, UUID programmeId, int semester, String academicYear) {
        return queryList(SELECT + """
                 WHERE coalesce(c.university_id, c.institution_id) = :owner AND c.programme_id = :prog
                   AND c.semester_no = :sem AND c.academic_year = :ay AND c.verification_status <> 'OUTDATED'""",
                Map.of("owner", syllabusOwner, "prog", programmeId, "sem", semester, "ay", academicYear));
    }

    /** Curricula the student is using for their active profile. */
    public List<Curriculum> linkedToActiveProfile(UUID userId) {
        return queryList(SELECT + """
                 JOIN academic_profile_curricula apc ON apc.curriculum_id = c.id
                 JOIN academic_profiles ap ON ap.id = apc.academic_profile_id
                 WHERE ap.user_id = :userId AND ap.active ORDER BY c.created_at""", Map.of("userId", userId));
    }

    public UUID insertPrivate(UUID ownerId, AcademicProfile p, UUID sourceDocumentId) {
        return jdbc.queryForObject("""
                INSERT INTO curricula (institution_id, university_id, programme_id, regulation_id, semester_no, academic_year,
                    verification_status, visibility, owner_user_id, source_document_id)
                VALUES (:inst, :uni, :prog, :reg, :sem, :ay, 'STUDENT_UPLOADED', 'PRIVATE', :owner, :doc) RETURNING id""",
                new MapSqlParameterSource("inst", p.institutionId()).addValue("uni", p.universityId())
                        .addValue("prog", p.programmeId()).addValue("reg", p.regulationId())
                        .addValue("sem", p.currentSemester()).addValue("ay", p.academicYear())
                        .addValue("owner", ownerId).addValue("doc", sourceDocumentId), UUID.class);
    }

    public void link(UUID profileId, UUID curriculumId) {
        jdbc.update("""
                INSERT INTO academic_profile_curricula (academic_profile_id, curriculum_id) VALUES (:p, :c)
                ON CONFLICT DO NOTHING""", new MapSqlParameterSource("p", profileId).addValue("c", curriculumId));
    }

    public void unlink(UUID profileId, UUID curriculumId) {
        jdbc.update("DELETE FROM academic_profile_curricula WHERE academic_profile_id = :p AND curriculum_id = :c",
                new MapSqlParameterSource("p", profileId).addValue("c", curriculumId));
    }

    /** Counts a confirmation once per student; returns true if it was new. */
    public boolean addConfirmation(UUID curriculumId, UUID userId) {
        int added = jdbc.update("""
                INSERT INTO curriculum_confirmations (curriculum_id, user_id) VALUES (:c, :u) ON CONFLICT DO NOTHING""",
                new MapSqlParameterSource("c", curriculumId).addValue("u", userId));
        if (added > 0) {
            jdbc.update("UPDATE curricula SET confirmations_count = confirmations_count + 1 WHERE id = :c",
                    new MapSqlParameterSource("c", curriculumId));
        }
        return added > 0;
    }

    public void markOutdated(UUID id, UUID supersededBy) {
        jdbc.update("UPDATE curricula SET verification_status = 'OUTDATED', updated_at = now() WHERE id = :id",
                new MapSqlParameterSource("id", id));
        jdbc.update("UPDATE curricula SET supersedes_curriculum_id = :old WHERE id = :new",
                new MapSqlParameterSource("old", id).addValue("new", supersededBy));
    }

    public void touch(UUID id) {
        jdbc.update("UPDATE curricula SET updated_at = now(), version_lock = version_lock + 1 WHERE id = :id",
                new MapSqlParameterSource("id", id));
    }

    public long subjectCount(UUID curriculumId) {
        return count("SELECT count(*) FROM subjects WHERE curriculum_id = :c", new MapSqlParameterSource("c", curriculumId));
    }

    public List<String> subjectNames(UUID curriculumId) {
        return jdbc.queryForList("SELECT name FROM subjects WHERE curriculum_id = :c ORDER BY order_index, name",
                new MapSqlParameterSource("c", curriculumId), String.class);
    }
}
