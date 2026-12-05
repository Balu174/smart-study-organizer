package com.smartstudy.academic;

import com.smartstudy.common.jdbc.BaseJdbcRepository;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AcademicProfileRepository extends BaseJdbcRepository<AcademicProfile, UUID> {

    public AcademicProfileRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc, (rs, i) -> new AcademicProfile(uuid(rs, "id"), uuid(rs, "user_id"), uuid(rs, "institution_id"),
                uuid(rs, "university_id"), uuid(rs, "programme_id"), uuid(rs, "regulation_id"),
                rs.getBoolean("regulation_confirmed"), rs.getInt("current_year"), rs.getInt("current_semester"),
                rs.getString("academic_year"), rs.getString("exam_pattern_notes"), rs.getInt("version")));
    }

    public Optional<AcademicProfile> findActive(UUID userId) {
        return queryOne("SELECT * FROM academic_profiles WHERE user_id = :userId AND active", Map.of("userId", userId));
    }

    public UUID insert(AcademicProfile p) {
        return jdbc.queryForObject("""
                INSERT INTO academic_profiles (user_id, institution_id, university_id, programme_id, regulation_id,
                    regulation_confirmed, current_year, current_semester, academic_year, exam_pattern_notes, active)
                VALUES (:userId, :inst, :uni, :prog, :reg, :regConfirmed, :year, :sem, :ay, :notes, true)
                RETURNING id""", params(p), UUID.class);
    }

    public void update(AcademicProfile p) {
        updateWithVersion("""
                UPDATE academic_profiles SET institution_id = :inst, university_id = :uni, programme_id = :prog,
                    regulation_id = :reg, regulation_confirmed = :regConfirmed, current_year = :year, current_semester = :sem,
                    academic_year = :ay, exam_pattern_notes = :notes, version = version + 1, updated_at = now()
                WHERE id = :id AND user_id = :userId AND version = :version""", params(p));
    }

    /** Moving to a new semester/programme starts a fresh profile; the old one is kept (inactive) as history. */
    public void deactivate(UUID userId, UUID profileId) {
        jdbc.update("UPDATE academic_profiles SET active = false, updated_at = now() WHERE id = :id AND user_id = :userId",
                new MapSqlParameterSource("id", profileId).addValue("userId", userId));
    }

    public void confirmRegulation(UUID userId, UUID profileId, UUID regulationId) {
        jdbc.update("""
                UPDATE academic_profiles SET regulation_id = :reg, regulation_confirmed = true, version = version + 1, updated_at = now()
                WHERE id = :id AND user_id = :userId""",
                new MapSqlParameterSource("id", profileId).addValue("userId", userId).addValue("reg", regulationId));
    }

    private static MapSqlParameterSource params(AcademicProfile p) {
        return new MapSqlParameterSource()
                .addValue("id", p.id()).addValue("userId", p.userId()).addValue("inst", p.institutionId())
                .addValue("uni", p.universityId()).addValue("prog", p.programmeId()).addValue("reg", p.regulationId())
                .addValue("regConfirmed", p.regulationConfirmed()).addValue("year", p.currentYear())
                .addValue("sem", p.currentSemester()).addValue("ay", p.academicYear())
                .addValue("notes", p.examPatternNotes()).addValue("version", p.version());
    }
}
