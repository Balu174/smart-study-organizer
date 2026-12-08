package com.smartstudy.motivation;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Evaluates the seeded badge criteria ({@code {"metric": "...", "atLeast": n}}) against the student's own records.
 * Badges are earned from real learning evidence only; nothing here looks at logins or page views.
 */
@Service
public class BadgeService {

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper mapper;

    public BadgeService(NamedParameterJdbcTemplate jdbc, JsonMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    /** Awards every badge whose criterion is now met. Returns the codes newly earned. */
    public List<String> evaluate(UUID userId) {
        record B(UUID id, String code, String criteria) {}
        List<B> open = jdbc.query("""
                SELECT b.id, b.code, b.criteria::text AS criteria FROM badges b
                WHERE NOT EXISTS (SELECT 1 FROM user_badges ub WHERE ub.badge_id = b.id AND ub.user_id = :u)""",
                Map.of("u", userId), (rs, i) -> new B((UUID) rs.getObject("id"), rs.getString("code"), rs.getString("criteria")));
        List<String> earned = new java.util.ArrayList<>();
        for (B b : open) {
            JsonNode c = mapper.readTree(b.criteria());
            double value = metric(userId, c.path("metric").asString(""));
            if (value >= c.path("atLeast").asDouble(Double.MAX_VALUE)) {
                int rows = jdbc.update("INSERT INTO user_badges (user_id, badge_id, source_ref) VALUES (:u, :b, :s) ON CONFLICT DO NOTHING",
                        Map.of("u", userId, "b", b.id(), "s", c.path("metric").asString("")));
                if (rows == 1) {
                    earned.add(b.code());
                }
            }
        }
        return earned;
    }

    double metric(UUID userId, String metric) {
        MapSqlParameterSource p = new MapSqlParameterSource("u", userId);
        String sql = switch (metric) {
            case "GRADED_ATTEMPTS" -> "SELECT count(*) FROM attempts WHERE user_id = :u AND submitted";
            case "GAPS_RESOLVED" -> "SELECT count(*) FROM gap_diagnoses WHERE user_id = :u AND status = 'RESOLVED'";
            case "STREAK_REPAIRED" -> "SELECT count(*) FROM streaks WHERE user_id = :u AND last_repair_at IS NOT NULL";
            case "CONCEPTS_DEMONSTRATED" -> """
                    SELECT count(*) FROM concept_mastery WHERE user_id = :u AND state IN ('DEMONSTRATED_UNDERSTANDING', 'MASTERED')""";
            case "PLAN_FOLLOWED_PERCENT" -> """
                    SELECT coalesce(max(CASE WHEN due >= 10 THEN 100.0 * done / due ELSE 0 END), 0) FROM (
                      SELECT r.id, count(*) FILTER (WHERE i.scheduled_date <= current_date AND i.status <> 'DEPRIORITISED') AS due,
                             count(*) FILTER (WHERE i.scheduled_date <= current_date AND i.status = 'DONE') AS done
                      FROM roadmaps r JOIN roadmap_items i ON i.roadmap_id = r.id
                      WHERE r.user_id = :u AND r.domain = 'ACADEMIC' GROUP BY r.id) x""";
            case "MILESTONES_COMPLETED" -> """
                    SELECT count(*) FROM project_milestones m JOIN projects pr ON pr.id = m.project_id
                    WHERE pr.user_id = :u AND m.status = 'COMPLETED'""";
            case "EXPLORE_DONE" -> """
                    SELECT count(*) FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id
                    WHERE r.user_id = :u AND i.activity_type = 'EXPLORATION' AND i.status = 'DONE'""";
            case "LONGEST_STREAK" -> "SELECT coalesce(max(longest_length), 0) FROM streaks WHERE user_id = :u";
            case "BOTH_SECTIONS_WEEK" -> """
                    SELECT count(*) FROM (SELECT date_trunc('week', activity_date) FROM daily_activity WHERE user_id = :u
                      GROUP BY 1 HAVING bool_or('ACADEMIC' = ANY(domains)) AND bool_or('SKILL' = ANY(domains))) w""";
            case "RETENTION_PASSED" -> """
                    SELECT count(*) FROM practice_sessions WHERE user_id = :u AND session_type = 'RETENTION_CHECK'
                      AND status = 'COMPLETED' AND max_score > 0 AND score >= 0.7 * max_score""";
            case "WRITTEN_ANSWERS" -> """
                    SELECT count(*) FROM attempts a JOIN questions q ON q.id = a.question_id
                    WHERE a.user_id = :u AND a.submitted AND q.question_type IN ('SHORT_ANSWER', 'LONG_ANSWER')""";
            case "CODE_FIXED" -> """
                    SELECT count(DISTINCT a2.question_id) FROM attempts a1
                    JOIN attempts a2 ON a2.user_id = a1.user_id AND a2.question_id = a1.question_id AND a2.created_at > a1.created_at
                    JOIN questions q ON q.id = a1.question_id
                    WHERE a1.user_id = :u AND q.question_type = 'CODE' AND a1.submitted AND a2.submitted
                      AND a1.is_correct = false AND a2.is_correct = true""";
            default -> null;
        };
        if (sql == null) {
            return 0;
        }
        Double v = jdbc.queryForObject("SELECT (" + sql.strip() + ")::float8", p, Double.class);
        return v == null ? 0 : v;
    }
}
