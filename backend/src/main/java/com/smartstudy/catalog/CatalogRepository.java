package com.smartstudy.catalog;

import com.smartstudy.catalog.CatalogDtos.InstitutionDto;
import com.smartstudy.catalog.CatalogDtos.ProgrammeDto;
import com.smartstudy.catalog.CatalogDtos.RegulationDto;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * The shared catalogue. A student sees verified entries, sample (demo) entries and entries they added
 * themselves; another student's unverified entries stay hidden until an admin verifies them.
 */
@Repository
public class CatalogRepository {

    /** Visibility rule used by every catalogue query (alias "x" is the table being read). */
    /**
     * Every catalogue entry is visible to every student (decision E-32): a college added by one student must be
     * selectable by classmates, otherwise they could neither find it nor add it again (duplicate check).
     * Unverified entries are labelled "Student added — not verified yet" and sorted after verified ones.
     * Kept as a named condition so a future moderation flag (e.g. hidden spam) has one place to go.
     */
    private static final String VISIBLE = "(x.id IS NOT NULL)";

    private final NamedParameterJdbcTemplate jdbc;

    public CatalogRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<InstitutionDto> searchInstitutions(UUID userId, String query, String type, int limit) {
        var p = new MapSqlParameterSource("userId", userId).addValue("limit", limit)
                .addValue("q", query == null ? "" : "%" + escapeLike(query.trim().toLowerCase()) + "%")
                .addValue("type", type);
        return jdbc.query("""
                SELECT x.*, u.name AS parent_name FROM institutions x
                LEFT JOIN institutions u ON u.id = x.parent_university_id
                WHERE %s AND (:q = '' OR lower(x.name) LIKE :q ESCAPE '\\' OR lower(coalesce(x.city, '')) LIKE :q ESCAPE '\\')
                  AND (CAST(:type AS text) IS NULL OR x.type = :type)
                ORDER BY x.verified DESC, x.name LIMIT :limit""".formatted(VISIBLE), p,
                (rs, i) -> new InstitutionDto(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("type"),
                        rs.getString("city"), rs.getString("state"), rs.getObject("parent_university_id", UUID.class),
                        rs.getString("parent_name"), rs.getBoolean("verified"),
                        userId.equals(rs.getObject("added_by_user_id", UUID.class)), rs.getBoolean("is_sample")));
    }

    public Optional<InstitutionDto> findInstitution(UUID userId, UUID id) {
        return jdbc.query("""
                SELECT x.*, u.name AS parent_name FROM institutions x
                LEFT JOIN institutions u ON u.id = x.parent_university_id
                WHERE x.id = :id AND %s""".formatted(VISIBLE), new MapSqlParameterSource("userId", userId).addValue("id", id),
                (rs, i) -> new InstitutionDto(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("type"),
                        rs.getString("city"), rs.getString("state"), rs.getObject("parent_university_id", UUID.class),
                        rs.getString("parent_name"), rs.getBoolean("verified"),
                        userId.equals(rs.getObject("added_by_user_id", UUID.class)), rs.getBoolean("is_sample")))
                .stream().findFirst();
    }

    public UUID insertInstitution(UUID userId, CatalogDtos.NewInstitution n) {
        return jdbc.queryForObject("""
                INSERT INTO institutions (name, type, city, state, parent_university_id, verified, added_by_user_id)
                VALUES (:name, :type, :city, :state, :parent, false, :userId) RETURNING id""",
                new MapSqlParameterSource("userId", userId).addValue("name", n.name().trim()).addValue("type", n.type())
                        .addValue("city", blankToNull(n.city())).addValue("state", blankToNull(n.state()))
                        .addValue("parent", n.parentUniversityId()), UUID.class);
    }

    public boolean institutionNameTakenForUser(UUID userId, String name) {
        Boolean b = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM institutions x WHERE lower(x.name) = lower(:name) AND "
                + VISIBLE + ")", new MapSqlParameterSource("userId", userId).addValue("name", name.trim()), Boolean.class);
        return Boolean.TRUE.equals(b);
    }

    public List<ProgrammeDto> programmes(UUID userId, UUID institutionId) {
        return jdbc.query("SELECT * FROM programmes x WHERE x.institution_id = :inst AND " + VISIBLE + " ORDER BY x.name",
                new MapSqlParameterSource("userId", userId).addValue("inst", institutionId),
                (rs, i) -> new ProgrammeDto(rs.getObject("id", UUID.class), rs.getObject("institution_id", UUID.class),
                        rs.getString("name"), rs.getString("level"), rs.getInt("duration_semesters"), rs.getBoolean("verified"),
                        userId.equals(rs.getObject("added_by_user_id", UUID.class)), rs.getBoolean("is_sample")));
    }

    public Optional<ProgrammeDto> findProgramme(UUID userId, UUID id) {
        return jdbc.query("SELECT * FROM programmes x WHERE x.id = :id AND " + VISIBLE,
                new MapSqlParameterSource("userId", userId).addValue("id", id),
                (rs, i) -> new ProgrammeDto(rs.getObject("id", UUID.class), rs.getObject("institution_id", UUID.class),
                        rs.getString("name"), rs.getString("level"), rs.getInt("duration_semesters"), rs.getBoolean("verified"),
                        userId.equals(rs.getObject("added_by_user_id", UUID.class)), rs.getBoolean("is_sample")))
                .stream().findFirst();
    }

    public UUID insertProgramme(UUID userId, CatalogDtos.NewProgramme n) {
        return jdbc.queryForObject("""
                INSERT INTO programmes (institution_id, name, level, duration_semesters, verified, added_by_user_id)
                VALUES (:inst, :name, :level, :dur, false, :userId) RETURNING id""",
                new MapSqlParameterSource("userId", userId).addValue("inst", n.institutionId()).addValue("name", n.name().trim())
                        .addValue("level", n.level()).addValue("dur", n.durationSemesters()), UUID.class);
    }

    public List<RegulationDto> regulations(UUID userId, UUID programmeId) {
        return jdbc.query("SELECT * FROM curriculum_regulations x WHERE x.programme_id = :prog AND " + VISIBLE + " ORDER BY x.code",
                new MapSqlParameterSource("userId", userId).addValue("prog", programmeId), (rs, i) -> regulation(rs, userId));
    }

    public Optional<RegulationDto> findRegulation(UUID userId, UUID id) {
        return jdbc.query("SELECT * FROM curriculum_regulations x WHERE x.id = :id AND " + VISIBLE,
                new MapSqlParameterSource("userId", userId).addValue("id", id), (rs, i) -> regulation(rs, userId))
                .stream().findFirst();
    }

    public UUID insertRegulation(UUID userId, CatalogDtos.NewRegulation n) {
        return jdbc.queryForObject("""
                INSERT INTO curriculum_regulations (programme_id, code, effective_from_academic_year, description, verified, added_by_user_id)
                VALUES (:prog, :code, :from, :desc, false, :userId) RETURNING id""",
                new MapSqlParameterSource("userId", userId).addValue("prog", n.programmeId()).addValue("code", n.code().trim())
                        .addValue("from", blankToNull(n.effectiveFromAcademicYear())).addValue("desc", blankToNull(n.description())),
                UUID.class);
    }

    private static RegulationDto regulation(java.sql.ResultSet rs, UUID userId) throws java.sql.SQLException {
        return new RegulationDto(rs.getObject("id", UUID.class), rs.getObject("programme_id", UUID.class), rs.getString("code"),
                rs.getString("effective_from_academic_year"), rs.getString("description"), rs.getBoolean("verified"),
                userId.equals(rs.getObject("added_by_user_id", UUID.class)), rs.getBoolean("is_sample"));
    }

    static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
