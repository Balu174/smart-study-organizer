package com.smartstudy.motivation;

import com.smartstudy.common.time.UserTimeService;
import com.smartstudy.user.model.UserPreferences;
import com.smartstudy.user.service.UserCalendar;
import com.smartstudy.user.service.UserService;
import java.sql.Date;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Streaks, daily activity, missions and the weekly goal (M.18). All rules live here and in {@link StreakRules};
 * the browser only displays the result.
 */
@Service
public class MotivationService {

    private final NamedParameterJdbcTemplate jdbc;
    private final UserTimeService time;
    private final UserCalendar calendar;
    private final UserService users;
    private final XpService xp;
    private final BadgeService badges;

    public MotivationService(NamedParameterJdbcTemplate jdbc, UserTimeService time, UserCalendar calendar, UserService users,
                             XpService xp, BadgeService badges) {
        this.jdbc = jdbc;
        this.time = time;
        this.calendar = calendar;
        this.users = users;
        this.xp = xp;
        this.badges = badges;
    }

    /** What one learning event adds to today's activity. */
    public record Credit(String domain, int actions, int practiceAttempts, int minutes, int items) {}

    // ---------------------------------------------------------------- recording

    /** Adds learning credit for today (in the student's timezone) and updates the streak, badges and missions. */
    @Transactional
    public void record(UUID userId, Credit c) {
        String tz = calendar.timezone(userId);
        LocalDate today = time.today(tz);
        Integer before = jdbc.query("SELECT practice_attempts FROM daily_activity WHERE user_id = :u AND activity_date = :d",
                new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(today)),
                (rs, i) -> rs.getInt(1)).stream().findFirst().orElse(0);
        int actions = c.actions() + ((before + c.practiceAttempts()) / 3 - before / 3);
        jdbc.update("""
                INSERT INTO daily_activity (user_id, activity_date, meaningful_actions, practice_attempts, minutes_estimate, items_done, domains)
                VALUES (:u, :d, :a, :p, :m, :i, CAST(:dom AS text[]))
                ON CONFLICT (user_id, activity_date) DO UPDATE SET
                    meaningful_actions = daily_activity.meaningful_actions + :a,
                    practice_attempts = daily_activity.practice_attempts + :p,
                    minutes_estimate = daily_activity.minutes_estimate + :m,
                    items_done = daily_activity.items_done + :i,
                    domains = (SELECT coalesce(array_agg(DISTINCT x), '{}') FROM unnest(daily_activity.domains || CAST(:dom AS text[])) x)""",
                new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(today)).addValue("a", actions)
                        .addValue("p", c.practiceAttempts()).addValue("m", c.minutes()).addValue("i", c.items())
                        .addValue("dom", c.domain() == null ? "{}" : "{" + c.domain() + "}"));
        StreakState s = loadStreak(userId, today);
        s = StreakRules.catchUp(s, today, restDays(userId));
        var day = jdbc.queryForMap("SELECT meaningful_actions, qualified FROM daily_activity WHERE user_id = :u AND activity_date = :d",
                new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(today)));
        int todayActions = ((Number) day.get("meaningful_actions")).intValue();
        if (todayActions >= 1 && !(Boolean) day.get("qualified")) {
            s = StreakRules.qualify(s, today);
            jdbc.update("UPDATE daily_activity SET qualified = true WHERE user_id = :u AND activity_date = :d",
                    new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(today)));
        }
        if (todayActions >= StreakRules.COMEBACK_ACTIONS && StreakRules.canRepair(s, today, time.now())) {
            s = StreakRules.repair(s, time.now());
        }
        saveStreak(userId, s);
        badges.evaluate(userId);
        refreshMissions(userId, tz, today, false);
    }

    // ---------------------------------------------------------------- streak storage

    private StreakState loadStreak(UUID userId, LocalDate today) {
        List<StreakState> rows = jdbc.query("SELECT * FROM streaks WHERE user_id = :u FOR UPDATE", Map.of("u", userId), (rs, i) -> {
            Date q = rs.getDate("last_qualified_date");
            Date r = rs.getDate("repair_until");
            java.sql.Timestamp rep = rs.getTimestamp("last_repair_at");
            return new StreakState(rs.getInt("current_length"), rs.getInt("longest_length"), q == null ? null : q.toLocalDate(),
                    rs.getDate("last_processed_date").toLocalDate(), rs.getInt("freezes_available"), rs.getInt("qualified_since_freeze"),
                    rep == null ? null : rep.toInstant(), rs.getInt("broken_length"), r == null ? null : r.toLocalDate());
        });
        if (!rows.isEmpty()) {
            return rows.getFirst();
        }
        StreakState fresh = StreakState.fresh(today);
        jdbc.update("INSERT INTO streaks (user_id, last_processed_date) VALUES (:u, :d) ON CONFLICT DO NOTHING",
                new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(fresh.lastProcessed())));
        return fresh;
    }

    private void saveStreak(UUID userId, StreakState s) {
        jdbc.update("""
                UPDATE streaks SET current_length = :c, longest_length = :l, last_qualified_date = :q, last_processed_date = :p,
                    freezes_available = :f, qualified_since_freeze = :sf, last_repair_at = :ra, broken_length = :bl,
                    repair_until = :ru, updated_at = now() WHERE user_id = :u""",
                new MapSqlParameterSource("u", userId).addValue("c", s.current()).addValue("l", s.longest())
                        .addValue("q", s.lastQualified() == null ? null : Date.valueOf(s.lastQualified()))
                        .addValue("p", Date.valueOf(s.lastProcessed())).addValue("f", s.freezes()).addValue("sf", s.sinceFreeze())
                        .addValue("ra", s.lastRepairAt() == null ? null : java.sql.Timestamp.from(s.lastRepairAt()))
                        .addValue("bl", s.brokenLength()).addValue("ru", s.repairUntil() == null ? null : Date.valueOf(s.repairUntil())));
    }

    private Set<DayOfWeek> restDays(UUID userId) {
        List<DayOfWeek> rest = users.preferences(userId).restDays();
        return rest == null || rest.isEmpty() ? EnumSet.noneOf(DayOfWeek.class) : EnumSet.copyOf(rest);
    }

    // ---------------------------------------------------------------- summary

    @Transactional
    public Map<String, Object> summary(UUID userId) {
        String tz = calendar.timezone(userId);
        LocalDate today = time.today(tz);
        UserPreferences prefs = users.preferences(userId);
        StreakState s = StreakRules.catchUp(loadStreak(userId, today), today, restDays(userId));
        saveStreak(userId, s);
        int actionsToday = jdbc.query("SELECT meaningful_actions FROM daily_activity WHERE user_id = :u AND activity_date = :d",
                new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(today)), (rs, i) -> rs.getInt(1)).stream().findFirst().orElse(0);
        boolean restToday = restDays(userId).contains(today.getDayOfWeek());

        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Object> streak = new LinkedHashMap<>();
        streak.put("current", s.current());
        streak.put("longest", s.longest());
        streak.put("freezes", s.freezes());
        streak.put("qualifiedToday", actionsToday >= 1);
        streak.put("restDayToday", restToday);
        boolean comeback = StreakRules.canRepair(s, today, time.now());
        streak.put("comeback", comeback ? Map.of("brokenLength", s.brokenLength(), "until", s.repairUntil().toString(),
                "progress", Math.min(StreakRules.COMEBACK_ACTIONS, actionsToday), "target", StreakRules.COMEBACK_ACTIONS) : null);
        out.put("streak", streak);
        out.put("xp", Map.of("today", xp.earnedToday(userId, tz), "total", xp.total(userId),
                "practiceToday", xp.practiceToday(userId, tz), "practiceCap", XpService.DAILY_PRACTICE_CAP));
        out.put("badges", badgeList(userId));
        out.put("missions", refreshMissions(userId, tz, today, restToday));
        out.put("weeklyGoal", weeklyGoal(userId, today));
        out.put("reminder", reminder(userId, prefs, tz, today, s, actionsToday, restToday));
        out.put("recentXp", jdbc.queryForList("""
                SELECT amount, reason_code AS "reason", domain, created_at AS "at" FROM xp_ledger
                WHERE user_id = :u ORDER BY created_at DESC LIMIT 10""", Map.of("u", userId)));
        return out;
    }

    private List<Map<String, Object>> badgeList(UUID userId) {
        return jdbc.queryForList("""
                SELECT b.code, b.title, b.description, b.icon, ub.earned_at AS "earnedAt"
                FROM badges b LEFT JOIN user_badges ub ON ub.badge_id = b.id AND ub.user_id = :u
                ORDER BY ub.earned_at NULLS LAST, b.title""", Map.of("u", userId));
    }

    /** One gentle reminder at most per day, never in quiet hours, never on a rest day or after the day's learning. */
    private String reminder(UUID userId, UserPreferences prefs, String tz, LocalDate today, StreakState s, int actionsToday, boolean rest) {
        if (!prefs.remindersEnabled() || rest || actionsToday >= 1) {
            return null;
        }
        Boolean dismissed = jdbc.query("SELECT reminder_shown_on = :d FROM streaks WHERE user_id = :u",
                new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(today)), (rs, i) -> rs.getBoolean(1)).stream().findFirst().orElse(false);
        if (Boolean.TRUE.equals(dismissed)) {
            return null;
        }
        LocalTime now = time.now().atZone(UserTimeService.zone(tz)).toLocalTime();
        if (inQuietHours(prefs.quietHours(), now)) {
            return null;
        }
        return s.current() > 0
                ? "Your " + s.current() + "-day streak is going well. Three practice questions today would keep it growing."
                : "A few minutes today is a good start. Answering three practice questions counts as a learning day.";
    }

    static boolean inQuietHours(UserPreferences.QuietHours q, LocalTime now) {
        if (q == null || q.start() == null || q.end() == null) {
            return false;
        }
        LocalTime start = LocalTime.parse(q.start());
        LocalTime end = LocalTime.parse(q.end());
        return start.equals(end) ? false : start.isBefore(end) ? !now.isBefore(start) && now.isBefore(end)
                : !now.isBefore(start) || now.isBefore(end);
    }

    @Transactional
    public void dismissReminder(UUID userId) {
        LocalDate today = time.today(calendar.timezone(userId));
        loadStreak(userId, today);
        jdbc.update("UPDATE streaks SET reminder_shown_on = :d WHERE user_id = :u",
                new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(today)));
    }

    // ---------------------------------------------------------------- weekly goal

    public Map<String, Object> weeklyGoal(UUID userId, LocalDate today) {
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        var target = jdbc.query("""
                SELECT target_minutes, target_items FROM weekly_goals WHERE user_id = :u AND week_start <= :w
                ORDER BY week_start DESC LIMIT 1""", new MapSqlParameterSource("u", userId).addValue("w", Date.valueOf(weekStart)),
                (rs, i) -> new int[] {rs.getInt(1), rs.getInt(2)}).stream().findFirst().orElse(new int[] {0, 0});
        var done = jdbc.queryForMap("""
                SELECT coalesce(sum(minutes_estimate), 0) AS m, coalesce(sum(items_done), 0) AS i FROM daily_activity
                WHERE user_id = :u AND activity_date BETWEEN :a AND :b""", new MapSqlParameterSource("u", userId)
                .addValue("a", Date.valueOf(weekStart)).addValue("b", Date.valueOf(weekStart.plusDays(6))));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("weekStart", weekStart.toString());
        m.put("targetMinutes", target[0]);
        m.put("targetItems", target[1]);
        m.put("progressMinutes", ((Number) done.get("m")).intValue());
        m.put("progressItems", ((Number) done.get("i")).intValue());
        return m;
    }

    @Transactional
    public Map<String, Object> setWeeklyGoal(UUID userId, int targetMinutes, int targetItems) {
        LocalDate today = time.today(calendar.timezone(userId));
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        jdbc.update("""
                INSERT INTO weekly_goals (user_id, week_start, target_minutes, target_items) VALUES (:u, :w, :m, :i)
                ON CONFLICT (user_id, week_start) DO UPDATE SET target_minutes = :m, target_items = :i""",
                new MapSqlParameterSource("u", userId).addValue("w", Date.valueOf(weekStart)).addValue("m", targetMinutes).addValue("i", targetItems));
        return weeklyGoal(userId, today);
    }

    // ---------------------------------------------------------------- missions

    /** Creates today's missions once, then updates their progress from the student's real records and pays each once. */
    List<Map<String, Object>> refreshMissions(UUID userId, String tz, LocalDate today, boolean restDay) {
        if (restDay) {
            return List.of();
        }
        Instant from = xp.startOfDay(tz);
        MapSqlParameterSource p = new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(today))
                .addValue("from", java.sql.Timestamp.from(from));
        Long existing = jdbc.queryForObject("SELECT count(*) FROM missions WHERE user_id = :u AND mission_date = :d", p, Long.class);
        if (existing != null && existing == 0) {
            createMissions(userId, p, today);
        }
        for (Map<String, Object> m : jdbc.queryForList("SELECT * FROM missions WHERE user_id = :u AND mission_date = :d", p)) {
            if (!"OPEN".equals(m.get("status"))) {
                continue;
            }
            int target = ((Number) m.get("target")).intValue();
            int progress = Math.min(target, missionProgress(p, (String) m.get("mission_type")));
            boolean done = progress >= target;
            jdbc.update("UPDATE missions SET progress = :pr, status = :st WHERE id = :id", new MapSqlParameterSource("pr", progress)
                    .addValue("st", done ? "DONE" : "OPEN").addValue("id", m.get("id")));
            if (done) {
                xp.award(userId, tz, ((Number) m.get("xp_reward")).intValue(), "MISSION", "MISSION", (UUID) m.get("id"), null, null, false);
            }
        }
        return jdbc.queryForList("""
                SELECT lane, mission_type AS "type", title, target, progress, status, xp_reward AS "xpReward" FROM missions
                WHERE user_id = :u AND mission_date = :d ORDER BY CASE lane WHEN 'MUST' THEN 0 WHEN 'SHOULD' THEN 1 ELSE 2 END, title""", p);
    }

    private void createMissions(UUID userId, MapSqlParameterSource p, LocalDate today) {
        UserPreferences prefs = users.preferences(userId);
        int minutes = prefs.minutesFor(today.getDayOfWeek());
        Long planned = jdbc.queryForObject("""
                SELECT count(*) FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id
                WHERE r.user_id = :u AND r.status = 'ACTIVE' AND i.scheduled_date = :d AND i.status <> 'DEPRIORITISED'""", p, Long.class);
        Long weak = jdbc.queryForObject("""
                SELECT count(*) FROM concept_mastery WHERE user_id = :u AND (state = 'NEEDS_REVISION'
                    OR (state IN ('DEMONSTRATED_UNDERSTANDING', 'MASTERED') AND next_review_at <= now()))""", p, Long.class);
        List<Object[]> candidates = new ArrayList<>();
        if (planned != null && planned > 0) {
            int n = (int) Math.min(planned, minutes < 30 ? 1 : 2);
            candidates.add(new Object[] {"MUST", "PLAN_SESSIONS", "Complete today's " + n + " planned session" + (n == 1 ? "" : "s"), n, 15});
        }
        if (weak != null && weak > 0) {
            candidates.add(new Object[] {"SHOULD", "REVISE_WEAK", "Revise 1 topic that needs it", 1, 10});
        }
        int questions = minutes < 20 ? 3 : minutes < 60 ? 5 : 8;
        candidates.add(new Object[] {"SHOULD", "PRACTICE", "Answer " + questions + " practice questions", questions, 10});
        List<Object[]> chosen = new ArrayList<>(candidates.stream().limit(prefs.skillsPaused() ? 3 : 2).toList());
        if (!prefs.skillsPaused()) {
            chosen.add(new Object[] {"EXPLORE", "EXPLORE", "Optional: explore one new idea", 1, 5});
        }
        for (Object[] c : chosen) {
            jdbc.update("""
                    INSERT INTO missions (user_id, mission_date, lane, mission_type, title, target, xp_reward)
                    VALUES (:u, :d, :l, :t, :ti, :tg, :x) ON CONFLICT DO NOTHING""",
                    new MapSqlParameterSource("u", userId).addValue("d", Date.valueOf(today)).addValue("l", c[0]).addValue("t", c[1])
                            .addValue("ti", c[2]).addValue("tg", c[3]).addValue("x", c[4]));
        }
    }

    private int missionProgress(MapSqlParameterSource p, String type) {
        String sql = switch (type) {
            case "PLAN_SESSIONS" -> """
                    SELECT count(*) FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id
                    WHERE r.user_id = :u AND i.status = 'DONE' AND i.completed_at >= :from""";
            case "REVISE_WEAK" -> """
                    SELECT count(*) FROM practice_sessions WHERE user_id = :u AND session_type = 'RETENTION_CHECK'
                      AND status = 'COMPLETED' AND completed_at >= :from""";
            case "PRACTICE" -> "SELECT count(*) FROM attempts WHERE user_id = :u AND submitted AND NOT solution_viewed AND updated_at >= :from";
            case "EXPLORE" -> """
                    SELECT (SELECT count(*) FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id
                            WHERE r.user_id = :u AND i.activity_type = 'EXPLORATION' AND i.status = 'DONE' AND i.completed_at >= :from)
                         + (SELECT CASE WHEN count(*) >= 3 THEN 1 ELSE 0 END FROM attempts a JOIN practice_sessions s ON s.id = a.session_id
                            WHERE a.user_id = :u AND s.domain = 'SKILL' AND a.submitted AND NOT a.solution_viewed AND a.updated_at >= :from)""";
            default -> "SELECT 0";
        };
        Integer n = jdbc.queryForObject("SELECT (" + sql.strip() + ")::int", p, Integer.class);
        return n == null ? 0 : n;
    }
}
