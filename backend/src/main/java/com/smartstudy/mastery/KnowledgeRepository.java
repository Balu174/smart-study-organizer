package com.smartstudy.mastery;

import com.smartstudy.studio.ConceptRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Concepts, prerequisite edges and scopes for knowledge maps. Visibility uses the same rule as the Learning Studio. */
@Repository
public class KnowledgeRepository {

    public record Node(UUID id, String title, String summary, Integer unitNumber, String unitTitle, MasteryState state, double score,
                       Instant nextReviewAt, Instant lastEvidenceAt, Instant retentionPassedAt, int estimatedMinutes) {}

    public record Edge(UUID concept, UUID prerequisite, String strength, String source, boolean confirmed, boolean mine) {}

    public record Scope(String kind, UUID id, String title, String domain, String mapMode) {}

    private final NamedParameterJdbcTemplate jdbc;

    public KnowledgeRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Scope> subject(UUID userId, UUID subjectId) {
        return jdbc.query("""
                SELECT s.id, s.name, s.map_mode FROM subjects s WHERE s.id = :s AND EXISTS (
                    SELECT 1 FROM units un JOIN concepts c ON c.unit_id = un.id WHERE un.subject_id = s.id AND """ + ConceptRepository.VISIBLE + ")",
                Map.of("s", subjectId, "u", userId),
                (rs, i) -> new Scope("SUBJECT", rs.getObject(1, UUID.class), rs.getString(2), "ACADEMIC", rs.getString(3))).stream().findFirst();
    }

    public Optional<Scope> track(UUID userId, UUID trackId) {
        return jdbc.query("SELECT id, title FROM skill_tracks WHERE id = :t AND (curated OR owner_user_id = :u)", Map.of("t", trackId, "u", userId),
                (rs, i) -> new Scope("TRACK", rs.getObject(1, UUID.class), rs.getString(2), "SKILL", "PREREQUISITE_GRAPH")).stream().findFirst();
    }

    public Optional<Scope> goal(UUID userId, UUID goalId) {
        return jdbc.query("SELECT id, title, skill_track_id FROM learning_goals WHERE id = :g AND user_id = :u", Map.of("g", goalId, "u", userId),
                (rs, i) -> {
                    UUID track = rs.getObject(3, UUID.class);
                    return track != null ? new Scope("TRACK", track, rs.getString(2), "SKILL", "PREREQUISITE_GRAPH")
                            : new Scope("GOAL", rs.getObject(1, UUID.class), rs.getString(2), "SKILL", "PREREQUISITE_GRAPH");
                }).stream().findFirst();
    }

    /** Subjects (from the student's curricula) and skill tracks/goals the student can map. */
    public List<Map<String, Object>> scopes(UUID userId, String domain) {
        if ("ACADEMIC".equals(domain)) {
            return jdbc.queryForList("""
                    SELECT DISTINCT s.id, s.name AS title, s.map_mode AS "mapMode", 'SUBJECT' AS kind FROM subjects s
                    JOIN units un ON un.subject_id = s.id JOIN concepts c ON c.unit_id = un.id
                    WHERE """ + ConceptRepository.VISIBLE + " ORDER BY s.name", Map.of("u", userId));
        }
        return jdbc.queryForList("""
                SELECT * FROM (
                  SELECT DISTINCT t.id, t.title, 'TRACK' AS kind FROM skill_tracks t
                  WHERE t.owner_user_id = :u OR EXISTS (SELECT 1 FROM learning_goals g WHERE g.user_id = :u AND g.skill_track_id = t.id)
                     OR EXISTS (SELECT 1 FROM concept_mastery m JOIN concepts c ON c.id = m.concept_id WHERE m.user_id = :u AND c.skill_track_id = t.id)
                  UNION
                  SELECT g.id, g.title, 'GOAL' FROM learning_goals g WHERE g.user_id = :u AND g.skill_track_id IS NULL
                     AND EXISTS (SELECT 1 FROM concepts c WHERE c.goal_id = g.id)) x ORDER BY title""", Map.of("u", userId));
    }

    public List<Node> nodes(UUID userId, Scope scope) {
        String where = switch (scope.kind()) {
            case "SUBJECT" -> " un.subject_id = :s";
            case "TRACK" -> " c.skill_track_id = :s";
            default -> " c.goal_id = :s";
        };
        return jdbc.query("""
                SELECT c.id, c.title, c.summary, un.number AS unit_number, un.title AS unit_title, coalesce(m.state, 'NOT_STARTED') AS state,
                       coalesce(m.mastery_score, 0) AS score, m.next_review_at, m.last_evidence_at, m.retention_passed_at, c.estimated_minutes
                FROM concepts c LEFT JOIN units un ON un.id = c.unit_id
                LEFT JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :u
                WHERE """ + where + " AND " + ConceptRepository.VISIBLE + " ORDER BY un.order_index, un.number, c.order_index, c.title",
                Map.of("s", scope.id(), "u", userId),
                (rs, i) -> new Node(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("summary"),
                        (Integer) rs.getObject("unit_number"), rs.getString("unit_title"), MasteryState.of(rs.getString("state")),
                        rs.getDouble("score"), inst(rs.getTimestamp("next_review_at")), inst(rs.getTimestamp("last_evidence_at")),
                        inst(rs.getTimestamp("retention_passed_at")), rs.getInt("estimated_minutes")));
    }

    /** Edges whose dependant is one of the concepts; student-added/AI edges only for their owner. */
    public List<Edge> edges(UUID userId, List<UUID> conceptIds) {
        if (conceptIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT concept_id, prerequisite_concept_id, strength, source, confirmed, added_by_user_id = :u AS mine
                FROM concept_prerequisites WHERE concept_id IN (:ids) AND (added_by_user_id IS NULL OR added_by_user_id = :u)
                ORDER BY created_at""", new MapSqlParameterSource("u", userId).addValue("ids", conceptIds),
                (rs, i) -> new Edge(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3), rs.getString(4),
                        rs.getBoolean(5), rs.getBoolean(6)));
    }

    /** Every edge reachable upwards from the given concepts (for cycle checks across scopes). */
    public List<Edge> ancestorEdges(UUID userId, UUID conceptId) {
        return jdbc.query("""
                WITH RECURSIVE up(concept_id, prerequisite_concept_id, strength, source, confirmed, added_by_user_id) AS (
                    SELECT concept_id, prerequisite_concept_id, strength, source, confirmed, added_by_user_id FROM concept_prerequisites
                    WHERE concept_id = :c AND (added_by_user_id IS NULL OR added_by_user_id = :u)
                  UNION
                    SELECT cp.concept_id, cp.prerequisite_concept_id, cp.strength, cp.source, cp.confirmed, cp.added_by_user_id
                    FROM concept_prerequisites cp JOIN up ON cp.concept_id = up.prerequisite_concept_id
                    WHERE cp.added_by_user_id IS NULL OR cp.added_by_user_id = :u)
                SELECT concept_id, prerequisite_concept_id, strength, source, confirmed, added_by_user_id = :u AS mine FROM up""",
                Map.of("c", conceptId, "u", userId),
                (rs, i) -> new Edge(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3), rs.getString(4),
                        rs.getBoolean(5), Boolean.TRUE.equals(rs.getObject(6))));
    }

    public List<Map<String, Object>> prerequisitesWithState(UUID userId, UUID conceptId) {
        return jdbc.queryForList("""
                SELECT c.id, c.title, cp.strength, cp.source, cp.confirmed, cp.added_by_user_id = :u AS mine,
                       coalesce(m.state, 'NOT_STARTED') AS state, coalesce(m.mastery_score, 0) AS score
                FROM concept_prerequisites cp JOIN concepts c ON c.id = cp.prerequisite_concept_id
                LEFT JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :u
                WHERE cp.concept_id = :c AND (cp.added_by_user_id IS NULL OR cp.added_by_user_id = :u)
                ORDER BY cp.strength DESC, c.order_index""", Map.of("c", conceptId, "u", userId));
    }

    public List<Map<String, Object>> dependants(UUID userId, UUID conceptId) {
        return jdbc.queryForList("""
                SELECT c.id, c.title, coalesce(m.state, 'NOT_STARTED') AS state FROM concept_prerequisites cp JOIN concepts c ON c.id = cp.concept_id
                LEFT JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :u
                WHERE cp.prerequisite_concept_id = :c AND (cp.added_by_user_id IS NULL OR cp.added_by_user_id = :u) AND """
                + ConceptRepository.VISIBLE + " ORDER BY c.order_index", Map.of("c", conceptId, "u", userId));
    }

    public Optional<Edge> edge(UUID userId, UUID conceptId, UUID prerequisiteId) {
        return edges(userId, List.of(conceptId)).stream().filter(e -> e.prerequisite().equals(prerequisiteId)).findFirst();
    }

    public void insertEdge(UUID userId, UUID conceptId, UUID prerequisiteId, String strength) {
        jdbc.update("""
                INSERT INTO concept_prerequisites (concept_id, prerequisite_concept_id, strength, source, confirmed, added_by_user_id)
                VALUES (:c, :p, :s, 'STUDENT_ADDED', true, :u)""", Map.of("c", conceptId, "p", prerequisiteId, "s", strength, "u", userId));
    }

    public boolean edgeExists(UUID conceptId, UUID prerequisiteId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM concept_prerequisites WHERE concept_id = :c AND prerequisite_concept_id = :p)",
                Map.of("c", conceptId, "p", prerequisiteId), Boolean.class));
    }

    public int deleteEdge(UUID userId, UUID conceptId, UUID prerequisiteId) {
        return jdbc.update("""
                DELETE FROM concept_prerequisites WHERE concept_id = :c AND prerequisite_concept_id = :p AND added_by_user_id = :u""",
                Map.of("c", conceptId, "p", prerequisiteId, "u", userId));
    }

    public int confirmEdge(UUID userId, UUID conceptId, UUID prerequisiteId) {
        return jdbc.update("""
                UPDATE concept_prerequisites SET confirmed = true WHERE concept_id = :c AND prerequisite_concept_id = :p AND added_by_user_id = :u""",
                Map.of("c", conceptId, "p", prerequisiteId, "u", userId));
    }

    /** Coverage board facts per topic: written answers practised, last evidence. */
    public Map<UUID, Integer> writtenPractice(UUID userId, List<UUID> conceptIds) {
        if (conceptIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Integer> out = new java.util.HashMap<>();
        jdbc.query("""
                SELECT q.primary_concept_id, count(*) FROM attempts a JOIN questions q ON q.id = a.question_id
                WHERE a.user_id = :u AND a.submitted AND q.question_type IN ('SHORT_ANSWER', 'LONG_ANSWER') AND q.primary_concept_id IN (:ids)
                GROUP BY q.primary_concept_id""", new MapSqlParameterSource("u", userId).addValue("ids", conceptIds),
                rs -> {
                    out.put(rs.getObject(1, UUID.class), rs.getInt(2));
                });
        return out;
    }

    public List<Map<String, Object>> relatedForTrack(UUID userId, UUID trackId) {
        return jdbc.queryForList("""
                SELECT DISTINCT s.id AS "subjectId", s.name AS title, cc.relation, cc.rationale FROM concept_connections cc
                JOIN subjects s ON s.id = cc.academic_subject_id
                WHERE cc.skill_track_id = :t AND (cc.user_id IS NULL OR cc.user_id = :u)""", Map.of("t", trackId, "u", userId));
    }

    private static Instant inst(Timestamp t) {
        return t == null ? null : t.toInstant();
    }
}
