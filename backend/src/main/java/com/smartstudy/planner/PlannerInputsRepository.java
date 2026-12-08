package com.smartstudy.planner;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Reads what the exam planner needs: the subject's topics with the student's state, prerequisites and PYQ signals. */
@Repository
public class PlannerInputsRepository {

    public record TopicRow(UUID id, String title, UUID unitId, int unitNumber, String unitTitle, int orderIndex,
                           int estimatedMinutes, String state, double masteryScore, int pace, Double examStyle) {}

    private final NamedParameterJdbcTemplate jdbc;

    public PlannerInputsRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<TopicRow> topicsOfSubject(UUID userId, UUID subjectId) {
        return jdbc.query("""
                SELECT c.id, c.title, c.unit_id, u.number AS unit_number, u.title AS unit_title, c.order_index, c.estimated_minutes,
                       coalesce(m.state, 'NOT_STARTED') AS state, coalesce(m.mastery_score, 0) AS mastery_score,
                       coalesce(m.student_pace_override, m.pace_level, 0) AS pace,
                       (SELECT avg(CASE WHEN a.max_score > 0 THEN a.score / a.max_score ELSE 0 END)
                        FROM attempts a JOIN practice_sessions ps ON ps.id = a.session_id JOIN questions q ON q.id = a.question_id
                        WHERE a.user_id = :u AND a.submitted AND ps.session_type IN ('MOCK_EXAM', 'PYQ_PRACTICE')
                          AND a.created_at >= now() - interval '60 days'
                          AND (q.primary_concept_id = c.id OR EXISTS (SELECT 1 FROM question_concepts qc WHERE qc.question_id = q.id
                                                                     AND qc.concept_id = c.id))) AS exam_style
                FROM concepts c JOIN units u ON u.id = c.unit_id
                LEFT JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :u
                WHERE u.subject_id = :s ORDER BY u.order_index, u.number, c.order_index""",
                new MapSqlParameterSource("u", userId).addValue("s", subjectId),
                (rs, i) -> new TopicRow(rs.getObject("id", UUID.class), rs.getString("title"), rs.getObject("unit_id", UUID.class),
                        rs.getInt("unit_number"), rs.getString("unit_title"), rs.getInt("order_index"), rs.getInt("estimated_minutes"),
                        rs.getString("state"), rs.getDouble("mastery_score"), rs.getInt("pace"),
                        rs.getObject("exam_style") == null ? null : rs.getDouble("exam_style")));
    }

    /** REQUIRED prerequisite edges among the subject's topics: concept → its prerequisites. */
    public Map<UUID, Set<UUID>> requiredPrerequisites(UUID subjectId) {
        Map<UUID, Set<UUID>> out = new HashMap<>();
        jdbc.query("""
                SELECT p.concept_id, p.prerequisite_concept_id FROM concept_prerequisites p
                JOIN concepts c ON c.id = p.concept_id JOIN units u ON u.id = c.unit_id
                WHERE u.subject_id = :s AND p.strength = 'REQUIRED' AND p.confirmed""", Map.of("s", subjectId),
                rs -> {
                    out.computeIfAbsent(rs.getObject(1, UUID.class), k -> new HashSet<>()).add(rs.getObject(2, UUID.class));
                });
        return out;
    }

    /** Marks of the student's previous-year questions per unit of the subject (empty when none are linked to units). */
    public Map<UUID, Double> pyqMarksByUnit(UUID userId, UUID subjectId) {
        Map<UUID, Double> out = new HashMap<>();
        jdbc.query("""
                SELECT unit_id, sum(coalesce(marks, 1)) FROM questions
                WHERE subject_id = :s AND origin = 'PREVIOUS_YEAR' AND unit_id IS NOT NULL
                  AND (owner_user_id = :u OR visibility <> 'PRIVATE')
                GROUP BY unit_id""", new MapSqlParameterSource("u", userId).addValue("s", subjectId),
                rs -> {
                    out.put(rs.getObject(1, UUID.class), rs.getDouble(2));
                });
        return out;
    }

    public String subjectCategory(UUID subjectId) {
        return jdbc.queryForObject("SELECT subject_category FROM subjects WHERE id = :s", Map.of("s", subjectId), String.class);
    }
}
