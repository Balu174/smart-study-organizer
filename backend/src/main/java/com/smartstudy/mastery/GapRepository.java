package com.smartstudy.mastery;

import com.smartstudy.common.jdbc.JsonbSupport;
import java.sql.Array;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;

@Repository
public class GapRepository {

    public record Gap(UUID id, UUID targetConceptId, String status, int step, String triggerSource, List<UUID> suspected, UUID gapConceptId,
                      UUID diagnosticSessionId, UUID remediationSessionId, UUID reassessmentSessionId, JsonNode findings, Instant createdAt) {}

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonbSupport json;

    public GapRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public UUID insert(UUID userId, UUID target, String trigger, List<UUID> suspected) {
        return jdbc.queryForObject("""
                INSERT INTO gap_diagnoses (user_id, target_concept_id, trigger_source, suspected_prerequisite_ids)
                VALUES (:u, :t, :tr, :s) RETURNING id""",
                new MapSqlParameterSource("u", userId).addValue("t", target).addValue("tr", trigger).addValue("s", suspected.toArray(UUID[]::new)),
                UUID.class);
    }

    public Optional<Gap> find(UUID userId, UUID id) {
        return jdbc.query("SELECT * FROM gap_diagnoses WHERE id = :id AND user_id = :u", Map.of("id", id, "u", userId), (rs, i) -> map(rs))
                .stream().findFirst();
    }

    public Optional<Gap> lock(UUID userId, UUID id) {
        return jdbc.query("SELECT * FROM gap_diagnoses WHERE id = :id AND user_id = :u FOR UPDATE", Map.of("id", id, "u", userId), (rs, i) -> map(rs))
                .stream().findFirst();
    }

    /** The unfinished diagnosis for a concept, if any (so the student can resume). */
    public Optional<Gap> active(UUID userId, UUID target) {
        return jdbc.query("""
                SELECT * FROM gap_diagnoses WHERE user_id = :u AND target_concept_id = :t AND status IN ('IN_PROGRESS', 'GAP_FOUND')
                ORDER BY created_at DESC LIMIT 1""", Map.of("u", userId, "t", target), (rs, i) -> map(rs)).stream().findFirst();
    }

    public void update(UUID userId, UUID id, String status, int step, UUID gapConcept, UUID diagnostic, UUID remediation, UUID reassessment,
                       Map<String, Object> findings) {
        jdbc.update("""
                UPDATE gap_diagnoses SET status = :st, step = :step, confirmed_gap_concept_id = :g, diagnostic_session_id = :d,
                    remediation_session_id = :r, reassessment_session_id = :ra, findings = :f, updated_at = now()
                WHERE id = :id AND user_id = :u""",
                new MapSqlParameterSource("id", id).addValue("u", userId).addValue("st", status).addValue("step", step).addValue("g", gapConcept)
                        .addValue("d", diagnostic).addValue("r", remediation).addValue("ra", reassessment).addValue("f", json.toJsonb(findings)));
    }

    public record Suspect(UUID id, String title, String summary, String strength, double score, int graded, String lastError, int depth) {}

    /** Direct REQUIRED/HELPFUL prerequisites, plus REQUIRED prerequisites one level further up, with the student's mastery. */
    public List<Suspect> suspects(UUID userId, UUID conceptId) {
        return jdbc.query("""
                WITH direct AS (
                    SELECT cp.prerequisite_concept_id AS id, cp.strength, 1 AS depth FROM concept_prerequisites cp
                    WHERE cp.concept_id = :c AND (cp.added_by_user_id IS NULL OR cp.added_by_user_id = :u)),
                second AS (
                    SELECT cp.prerequisite_concept_id AS id, cp.strength, 2 AS depth FROM concept_prerequisites cp JOIN direct d ON d.id = cp.concept_id
                    WHERE d.strength = 'REQUIRED' AND cp.strength = 'REQUIRED' AND (cp.added_by_user_id IS NULL OR cp.added_by_user_id = :u)
                      AND cp.prerequisite_concept_id NOT IN (SELECT id FROM direct)),
                allp AS (SELECT DISTINCT ON (id) id, strength, depth FROM (SELECT * FROM direct UNION ALL SELECT * FROM second) x ORDER BY id, depth)
                SELECT c.id, c.title, c.summary, a.strength, a.depth, coalesce(m.mastery_score, 0) AS score, coalesce(m.graded_attempts, 0) AS graded,
                       m.last_error_category FROM allp a JOIN concepts c ON c.id = a.id
                LEFT JOIN concept_mastery m ON m.concept_id = c.id AND m.user_id = :u""",
                Map.of("c", conceptId, "u", userId),
                (rs, i) -> new Suspect(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("summary"), rs.getString("strength"),
                        rs.getDouble("score"), rs.getInt("graded"), rs.getString("last_error_category"), rs.getInt("depth")));
    }

    public Map<String, Object> titles(List<UUID> ids) {
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        if (!ids.isEmpty()) {
            jdbc.query("SELECT id, title FROM concepts WHERE id IN (:ids)", Map.of("ids", ids), rs -> {
                out.put(rs.getString(1), rs.getString(2));
            });
        }
        return out;
    }

    private Gap map(java.sql.ResultSet rs) throws java.sql.SQLException {
        Array a = rs.getArray("suspected_prerequisite_ids");
        List<UUID> s = a == null ? List.of() : Arrays.asList((UUID[]) a.getArray());
        return new Gap(rs.getObject("id", UUID.class), rs.getObject("target_concept_id", UUID.class), rs.getString("status"), rs.getInt("step"),
                rs.getString("trigger_source"), s, rs.getObject("confirmed_gap_concept_id", UUID.class),
                rs.getObject("diagnostic_session_id", UUID.class), rs.getObject("remediation_session_id", UUID.class),
                rs.getObject("reassessment_session_id", UUID.class), json.read(rs, "findings", JsonNode.class), rs.getTimestamp("created_at").toInstant());
    }
}
