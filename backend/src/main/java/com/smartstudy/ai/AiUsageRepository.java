package com.smartstudy.ai;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Usage log and the daily token counters used for budgets. */
@Repository
public class AiUsageRepository {

    /** Row used for the all-users counter (a primary key cannot contain NULL). */
    public static final UUID GLOBAL = new UUID(0, 0);

    private final NamedParameterJdbcTemplate jdbc;

    public AiUsageRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long tokensUsed(UUID userId, LocalDate day) {
        List<Long> rows = jdbc.queryForList("SELECT tokens_used FROM ai_daily_usage WHERE user_id = :u AND usage_date = :d",
                Map.of("u", userId, "d", day), Long.class);
        return rows.isEmpty() ? 0 : rows.getFirst();
    }

    public void addUsage(UUID userId, LocalDate day, long tokens) {
        for (UUID id : userId == null ? List.of(GLOBAL) : List.of(userId, GLOBAL)) {
            jdbc.update("""
                    INSERT INTO ai_daily_usage (user_id, usage_date, tokens_used, requests) VALUES (:u, :d, :t, 1)
                    ON CONFLICT (user_id, usage_date) DO UPDATE
                    SET tokens_used = ai_daily_usage.tokens_used + :t, requests = ai_daily_usage.requests + 1""",
                    Map.of("u", id, "d", day, "t", tokens));
        }
    }

    public void log(UUID userId, AiFeature feature, String provider, String model, int in, int out, double cost,
                    int latencyMs, boolean success, String errorCode) {
        jdbc.update("""
                INSERT INTO ai_usage_log (user_id, feature, provider, model, input_tokens, output_tokens,
                                          estimated_cost_usd, latency_ms, success, error_code)
                VALUES (:u, :f, :p, :m, :in, :out, :c, :l, :s, :e)""",
                new MapSqlParameterSource().addValue("u", userId).addValue("f", feature.name()).addValue("p", provider)
                        .addValue("m", model).addValue("in", in).addValue("out", out).addValue("c", cost)
                        .addValue("l", latencyMs).addValue("s", success).addValue("e", errorCode));
    }

    /** Admin overview: tokens and estimated cost per feature per day. */
    public List<Map<String, Object>> overview(int days) {
        return jdbc.queryForList("""
                SELECT created_at::date AS day, feature, count(*) AS calls, sum(input_tokens) AS input_tokens,
                       sum(output_tokens) AS output_tokens, sum(estimated_cost_usd) AS estimated_cost_usd,
                       count(*) FILTER (WHERE NOT success) AS failures
                FROM ai_usage_log WHERE created_at >= now() - make_interval(days => :days)
                GROUP BY 1, 2 ORDER BY 1 DESC, 2""", Map.of("days", days));
    }
}
