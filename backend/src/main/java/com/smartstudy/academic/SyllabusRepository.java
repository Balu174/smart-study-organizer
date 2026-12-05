package com.smartstudy.academic;

import com.smartstudy.academic.SyllabusDtos.SubjectSummary;
import com.smartstudy.academic.SyllabusDtos.TopicDto;
import com.smartstudy.common.graph.Dag;
import java.math.BigDecimal;
import java.sql.Array;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Subjects, units and topics (academic concepts) of a curriculum. Ownership is checked by the service. */
@Repository
public class SyllabusRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public SyllabusRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Ids needed for ownership checks: subject → curriculum. */
    public Optional<UUID> curriculumOfSubject(UUID subjectId) {
        return jdbc.queryForList("SELECT curriculum_id FROM subjects WHERE id = :id", Map.of("id", subjectId), UUID.class)
                .stream().findFirst();
    }

    public Optional<UUID> curriculumOfUnit(UUID unitId) {
        return jdbc.queryForList("SELECT s.curriculum_id FROM units u JOIN subjects s ON s.id = u.subject_id WHERE u.id = :id",
                Map.of("id", unitId), UUID.class).stream().findFirst();
    }

    public Optional<UUID> curriculumOfTopic(UUID conceptId) {
        return jdbc.queryForList("""
                SELECT s.curriculum_id FROM concepts c JOIN units u ON u.id = c.unit_id JOIN subjects s ON s.id = u.subject_id
                WHERE c.id = :id AND c.domain = 'ACADEMIC'""", Map.of("id", conceptId), UUID.class).stream().findFirst();
    }

    public Optional<UUID> subjectOfUnit(UUID unitId) {
        return jdbc.queryForList("SELECT subject_id FROM units WHERE id = :id", Map.of("id", unitId), UUID.class).stream().findFirst();
    }

    public Optional<UUID> subjectOfTopic(UUID conceptId) {
        return jdbc.queryForList("SELECT u.subject_id FROM concepts c JOIN units u ON u.id = c.unit_id WHERE c.id = :id",
                Map.of("id", conceptId), UUID.class).stream().findFirst();
    }

    public List<SubjectSummary> subjects(UUID userId, List<UUID> curriculumIds) {
        if (curriculumIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT s.*,
                    (SELECT count(*) FROM units u WHERE u.subject_id = s.id) AS unit_count,
                    (SELECT count(*) FROM concepts c JOIN units u ON u.id = c.unit_id WHERE u.subject_id = s.id) AS topic_count,
                    (SELECT count(*) FROM concepts c JOIN units u ON u.id = c.unit_id
                        JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :userId
                     WHERE u.subject_id = s.id AND m.state IN ('DEMONSTRATED_UNDERSTANDING', 'MASTERED')) AS understood
                FROM subjects s WHERE s.curriculum_id IN (:ids) ORDER BY s.order_index, s.name""",
                new MapSqlParameterSource("ids", curriculumIds).addValue("userId", userId),
                (rs, i) -> new SubjectSummary(rs.getObject("id", UUID.class), rs.getObject("curriculum_id", UUID.class),
                        rs.getString("code"), rs.getString("name"), rs.getBigDecimal("credits"), rs.getString("subject_category"),
                        rs.getString("map_mode"), rs.getInt("order_index"), rs.getLong("unit_count"), rs.getLong("topic_count"),
                        rs.getLong("understood")));
    }

    public Optional<Map<String, Object>> subjectRow(UUID subjectId) {
        return jdbc.queryForList("SELECT * FROM subjects WHERE id = :id", Map.of("id", subjectId)).stream().findFirst();
    }

    public List<Map<String, Object>> unitRows(UUID subjectId) {
        return jdbc.queryForList("SELECT * FROM units WHERE subject_id = :id ORDER BY order_index, number", Map.of("id", subjectId));
    }

    public List<TopicDto> topics(UUID userId, UUID subjectId) {
        Map<UUID, List<UUID>> prereqs = new HashMap<>();
        jdbc.query("""
                SELECT p.concept_id, p.prerequisite_concept_id FROM concept_prerequisites p
                JOIN concepts c ON c.id = p.concept_id JOIN units u ON u.id = c.unit_id WHERE u.subject_id = :s""",
                Map.of("s", subjectId), rs -> {
                    prereqs.computeIfAbsent(rs.getObject(1, UUID.class), k -> new ArrayList<>()).add(rs.getObject(2, UUID.class));
                });
        return jdbc.query("""
                SELECT c.*, coalesce(m.state, 'NOT_STARTED') AS state FROM concepts c JOIN units u ON u.id = c.unit_id
                LEFT JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :userId
                WHERE u.subject_id = :s ORDER BY u.order_index, c.order_index, c.title""",
                new MapSqlParameterSource("s", subjectId).addValue("userId", userId),
                (rs, i) -> {
                    UUID id = rs.getObject("id", UUID.class);
                    return new TopicDto(id, rs.getObject("unit_id", UUID.class), rs.getString("title"), rs.getString("summary"),
                            rs.getString("kind"), rs.getInt("estimated_minutes"), rs.getInt("difficulty"), rs.getInt("order_index"),
                            rs.getString("state"), prereqs.getOrDefault(id, List.of()));
                });
    }

    /** All prerequisite edges among a subject's topics (for cycle checks). */
    public List<Dag.Edge<UUID>> edgesForSubject(UUID subjectId) {
        return jdbc.query("""
                SELECT p.concept_id, p.prerequisite_concept_id FROM concept_prerequisites p
                JOIN concepts c ON c.id = p.concept_id JOIN units u ON u.id = c.unit_id WHERE u.subject_id = :s""",
                Map.of("s", subjectId), (rs, i) -> new Dag.Edge<>(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)));
    }

    public UUID insertSubject(UUID curriculumId, SyllabusDtos.SubjectInput in, String category, String mapMode) {
        Integer next = jdbc.queryForObject("SELECT coalesce(max(order_index), -1) + 1 FROM subjects WHERE curriculum_id = :c",
                Map.of("c", curriculumId), Integer.class);
        return jdbc.queryForObject("""
                INSERT INTO subjects (curriculum_id, code, name, credits, subject_category, map_mode, order_index)
                VALUES (:c, :code, :name, :credits, :cat, :mode, :idx) RETURNING id""",
                new MapSqlParameterSource("c", curriculumId).addValue("code", blank(in.code())).addValue("name", in.name().trim())
                        .addValue("credits", in.credits()).addValue("cat", category).addValue("mode", mapMode).addValue("idx", next),
                UUID.class);
    }

    public void updateSubject(UUID id, SyllabusDtos.SubjectInput in, String category, String mapMode) {
        jdbc.update("""
                UPDATE subjects SET code = :code, name = :name, credits = :credits, subject_category = :cat, map_mode = :mode,
                    updated_at = now() WHERE id = :id""",
                new MapSqlParameterSource("id", id).addValue("code", blank(in.code())).addValue("name", in.name().trim())
                        .addValue("credits", in.credits()).addValue("cat", category).addValue("mode", mapMode));
    }

    public void deleteSubject(UUID id) {
        jdbc.update("DELETE FROM subjects WHERE id = :id", Map.of("id", id));
    }

    public UUID insertUnit(UUID subjectId, Integer number, String title) {
        Integer next = jdbc.queryForObject("SELECT coalesce(max(number), 0) + 1 FROM units WHERE subject_id = :s",
                Map.of("s", subjectId), Integer.class);
        int n = number != null ? number : next;
        return jdbc.queryForObject("""
                INSERT INTO units (subject_id, number, title, order_index) VALUES (:s, :n, :t, :n) RETURNING id""",
                new MapSqlParameterSource("s", subjectId).addValue("n", n).addValue("t", title.trim()), UUID.class);
    }

    public void updateUnit(UUID id, Integer number, String title) {
        jdbc.update("""
                UPDATE units SET number = coalesce(:n, number), order_index = coalesce(:n, order_index), title = :t,
                    updated_at = now() WHERE id = :id""",
                new MapSqlParameterSource("id", id).addValue("n", number).addValue("t", title.trim()));
    }

    public void deleteUnit(UUID id) {
        jdbc.update("DELETE FROM units WHERE id = :id", Map.of("id", id));
    }

    public UUID insertTopic(UUID unitId, UUID ownerUserId, SyllabusDtos.TopicInput in) {
        Integer next = jdbc.queryForObject("SELECT coalesce(max(order_index), -1) + 1 FROM concepts WHERE unit_id = :u",
                Map.of("u", unitId), Integer.class);
        return jdbc.queryForObject("""
                INSERT INTO concepts (domain, unit_id, owner_user_id, title, summary, kind, estimated_minutes, difficulty, order_index)
                VALUES ('ACADEMIC', :u, :owner, :title, :summary, :kind, :min, :diff, :idx) RETURNING id""",
                topicParams(in).addValue("u", unitId).addValue("owner", ownerUserId).addValue("idx", next), UUID.class);
    }

    public void updateTopic(UUID id, SyllabusDtos.TopicInput in) {
        jdbc.update("""
                UPDATE concepts SET title = :title, summary = :summary, kind = :kind, estimated_minutes = :min,
                    difficulty = :diff, updated_at = now() WHERE id = :id AND domain = 'ACADEMIC'""",
                topicParams(in).addValue("id", id));
    }

    public void deleteTopic(UUID id) {
        jdbc.update("DELETE FROM concepts WHERE id = :id AND domain = 'ACADEMIC'", Map.of("id", id));
    }

    public void addPrerequisite(UUID conceptId, UUID prerequisiteId, UUID userId) {
        jdbc.update("""
                INSERT INTO concept_prerequisites (concept_id, prerequisite_concept_id, strength, source, confirmed, added_by_user_id)
                VALUES (:c, :p, 'REQUIRED', 'STUDENT_ADDED', true, :u) ON CONFLICT DO NOTHING""",
                new MapSqlParameterSource("c", conceptId).addValue("p", prerequisiteId).addValue("u", userId));
    }

    public void removePrerequisite(UUID conceptId, UUID prerequisiteId) {
        jdbc.update("DELETE FROM concept_prerequisites WHERE concept_id = :c AND prerequisite_concept_id = :p",
                new MapSqlParameterSource("c", conceptId).addValue("p", prerequisiteId));
    }

    private static MapSqlParameterSource topicParams(SyllabusDtos.TopicInput in) {
        return new MapSqlParameterSource().addValue("title", in.title().trim()).addValue("summary", blank(in.summary()))
                .addValue("kind", in.kind() == null ? "CONCEPTUAL" : in.kind())
                .addValue("min", in.estimatedMinutes() == null ? 45 : in.estimatedMinutes())
                .addValue("diff", in.difficulty() == null ? 2 : in.difficulty());
    }

    static BigDecimal decimal(Object o) {
        return o == null ? null : new BigDecimal(o.toString());
    }

    static UUID[] toArray(Array a) throws java.sql.SQLException {
        return a == null ? new UUID[0] : (UUID[]) a.getArray();
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
