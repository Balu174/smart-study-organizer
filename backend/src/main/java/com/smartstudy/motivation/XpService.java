package com.smartstudy.motivation;

import com.smartstudy.common.time.UserTimeService;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Awards XP (M.18). Every award goes through the ledger's unique key (user, reason, source type, source id), so
 * the same learning event can never pay twice. XP from practice items is capped per local day.
 */
@Service
public class XpService {

    public static final int DAILY_PRACTICE_CAP = 300;

    private final NamedParameterJdbcTemplate jdbc;
    private final UserTimeService time;

    public XpService(NamedParameterJdbcTemplate jdbc, UserTimeService time) {
        this.jdbc = jdbc;
        this.time = time;
    }

    /** XP for a correct practice answer: 5 × a difficulty factor between 1.0 (easy) and 2.0 (hardest). */
    public static int practiceAmount(Integer difficulty) {
        int d = difficulty == null ? 3 : Math.max(1, Math.min(5, difficulty));
        double factor = 1.0 + (d - 1) / 4.0;
        return (int) Math.round(5 * factor);
    }

    /**
     * Awards {@code amount} XP once. Returns the XP actually granted (0 when it was already granted, or the
     * day's practice cap is used up; a partly used cap grants only what is left).
     */
    public int award(UUID userId, String timezone, int amount, String reason, String sourceType, UUID sourceId,
                     String domain, UUID questionId, boolean practice) {
        int grant = amount;
        if (practice) {
            grant = Math.min(amount, DAILY_PRACTICE_CAP - practiceToday(userId, timezone));
        }
        if (grant <= 0) {
            return 0;
        }
        int rows = jdbc.update("""
                INSERT INTO xp_ledger (user_id, amount, reason_code, source_type, source_id, domain, question_id, practice)
                VALUES (:u, :a, :r, :st, :si, :d, :q, :p)
                ON CONFLICT (user_id, reason_code, source_type, source_id) DO NOTHING""",
                new MapSqlParameterSource("u", userId).addValue("a", grant).addValue("r", reason).addValue("st", sourceType)
                        .addValue("si", sourceId).addValue("d", domain).addValue("q", questionId).addValue("p", practice));
        return rows == 1 ? grant : 0;
    }

    /** True when this question already earned practice XP in the last 24 hours (no XP for re-answering it). */
    public boolean answeredRecently(UUID userId, UUID questionId) {
        Integer n = jdbc.queryForObject("""
                SELECT count(*)::int FROM xp_ledger WHERE user_id = :u AND question_id = :q AND reason_code = 'PRACTICE_CORRECT'
                  AND created_at > now() - interval '24 hours'""", new MapSqlParameterSource("u", userId).addValue("q", questionId),
                Integer.class);
        return n != null && n > 0;
    }

    public int practiceToday(UUID userId, String timezone) {
        Integer n = jdbc.queryForObject("""
                SELECT coalesce(sum(amount), 0)::int FROM xp_ledger
                WHERE user_id = :u AND practice AND created_at >= :from""",
                new MapSqlParameterSource("u", userId).addValue("from", java.sql.Timestamp.from(startOfDay(timezone))), Integer.class);
        return n == null ? 0 : n;
    }

    public int earnedToday(UUID userId, String timezone) {
        Integer n = jdbc.queryForObject("SELECT coalesce(sum(amount), 0)::int FROM xp_ledger WHERE user_id = :u AND created_at >= :from",
                new MapSqlParameterSource("u", userId).addValue("from", java.sql.Timestamp.from(startOfDay(timezone))), Integer.class);
        return n == null ? 0 : n;
    }

    public int total(UUID userId) {
        Integer n = jdbc.queryForObject("SELECT coalesce(sum(amount), 0)::int FROM xp_ledger WHERE user_id = :u",
                new MapSqlParameterSource("u", userId), Integer.class);
        return n == null ? 0 : n;
    }

    /** Start of the student's current local day, as an instant. */
    public java.time.Instant startOfDay(String timezone) {
        LocalDate today = time.today(timezone);
        return today.atStartOfDay(UserTimeService.zone(timezone)).toInstant();
    }
}
