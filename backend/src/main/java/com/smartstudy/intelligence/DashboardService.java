package com.smartstudy.intelligence;

import com.smartstudy.motivation.MotivationService;
import com.smartstudy.user.model.PrimaryIntent;
import com.smartstudy.user.model.User;
import com.smartstudy.user.service.UserCalendar;
import com.smartstudy.user.service.UserService;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the dashboard ("Central Student Intelligence", M.19) from one aggregated set of queries. New students with
 * nothing set up get one clear first step; once there is data, the lanes come from {@link NextActivityService}.
 */
@Service
public class DashboardService {

    private final UserService userService;
    private final NamedParameterJdbcTemplate jdbc;
    private final NextActivityService next;
    private final MotivationService motivation;
    private final UserCalendar calendar;

    public DashboardService(UserService userService, NamedParameterJdbcTemplate jdbc, NextActivityService next, MotivationService motivation,
                            UserCalendar calendar) {
        this.userService = userService;
        this.jdbc = jdbc;
        this.next = next;
        this.motivation = motivation;
        this.calendar = calendar;
    }

    /** Not read-only: reading the dashboard settles the streak for days that have passed and creates today's missions. */
    @Transactional
    public DashboardResponse build(UUID userId) {
        User user = userService.require(userId);
        LocalDate today = calendar.today(userId);
        MapSqlParameterSource p = new MapSqlParameterSource("userId", userId).addValue("today", Date.valueOf(today));

        var plan = next.plan(userId);
        Map<String, List<DashboardResponse.LaneItem>> lanes = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        plan.result().shown().forEach((lane, items) -> lanes.put(lane, items.stream().map(DashboardService::toItem).toList()));
        plan.result().all().forEach((lane, items) -> counts.put(lane, items.size()));

        var top = plan.result().nextUp();
        // A bare "explore" suggestion is not a real task: a new student gets the clear first setup step instead.
        DashboardResponse.NextUp nextUp = top == null || top.c().ref().startsWith("explore:") ? firstStep(user) : toNextUp(top);
        Map<String, Object> m = motivation.summary(userId);
        @SuppressWarnings("unchecked") Map<String, Object> streak = (Map<String, Object>) m.get("streak");
        @SuppressWarnings("unchecked") Map<String, Object> xp = (Map<String, Object>) m.get("xp");
        @SuppressWarnings("unchecked") List<Map<String, Object>> missions = (List<Map<String, Object>>) m.get("missions");
        @SuppressWarnings("unchecked") Map<String, Object> weekly = (Map<String, Object>) m.get("weeklyGoal");

        return new DashboardResponse(user.displayName(), user.onboardingCompleted(), user.primaryIntent() == null ? null : user.primaryIntent().name(),
                nextUp, lanes, counts, balanceNote(plan), progress(p, today), upcoming(p),
                new DashboardResponse.Streak((Integer) streak.get("current"), (Integer) streak.get("longest"), (Integer) streak.get("freezes"),
                        (Boolean) streak.get("qualifiedToday"), (Boolean) streak.get("restDayToday"), streak.get("comeback") != null),
                (Integer) xp.get("today"), (Integer) xp.get("total"), missions, weekly, (String) m.get("reminder"), recent(p));
    }

    /** All ranked items of one lane ("See all"). */
    @Transactional(readOnly = true)
    public List<DashboardResponse.LaneItem> lane(UUID userId, String lane) {
        var all = next.plan(userId).result().all().get(lane);
        return all == null ? List.of() : all.stream().map(DashboardService::toItem).toList();
    }

    private static String balanceNote(NextActivityService.Plan plan) {
        if (plan.skillsPaused()) {
            return "Skill suggestions are paused, so only College items are shown.";
        }
        if (plan.examSoon()) {
            long d = plan.daysToNextExam();
            return "Your next exam is " + (d == 0 ? "today" : d == 1 ? "tomorrow" : "in " + d + " days")
                    + ", so College items come first. A skill item stays visible so your own goals don't disappear.";
        }
        return null;
    }

    private static DashboardResponse.NextUp toNextUp(NextActivityRanker.Ranked r) {
        return new DashboardResponse.NextUp(r.c().ref(), r.c().title(), r.c().reason(), r.c().minutes(), r.c().action());
    }

    private static DashboardResponse.LaneItem toItem(NextActivityRanker.Ranked r) {
        var c = r.c();
        return new DashboardResponse.LaneItem(c.ref(), c.section(), c.title(), c.reason(), c.minutes(), c.action(), r.pinned());
    }

    private DashboardResponse.Progress progress(MapSqlParameterSource p, LocalDate today) {
        Boolean hasProfile = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM academic_profiles WHERE user_id = :userId AND active)", p, Boolean.class);
        var exam = jdbc.queryForList("""
                SELECT e.id, e.name, e.exam_date, (SELECT h.readiness FROM exam_readiness_history h WHERE h.exam_id = e.id AND h.user_id = e.user_id
                       ORDER BY h.day DESC LIMIT 1) AS readiness
                FROM exams e WHERE e.user_id = :userId AND e.status = 'UPCOMING' AND e.exam_date >= :today ORDER BY e.exam_date LIMIT 1""", p);
        var college = new DashboardResponse.CollegeProgress(Boolean.TRUE.equals(hasProfile), exam.isEmpty() ? null : (String) exam.getFirst().get("name"),
                exam.isEmpty() || exam.getFirst().get("readiness") == null ? null : ((Number) exam.getFirst().get("readiness")).intValue(),
                exam.isEmpty() ? null : exam.getFirst().get("exam_date").toString(), countDemonstrated(p, "ACADEMIC"));
        Long activeGoals = jdbc.queryForObject("SELECT count(*) FROM learning_goals WHERE user_id = :userId AND status = 'ACTIVE'", p, Long.class);
        var goal = jdbc.queryForList("""
                SELECT g.id, g.title, g.projected_completion_date,
                  (SELECT count(*) FILTER (WHERE i.status = 'DONE') * 100 / greatest(count(*), 1) FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id
                   WHERE r.goal_id = g.id AND r.status = 'ACTIVE') AS pct
                FROM learning_goals g WHERE g.user_id = :userId AND g.status = 'ACTIVE' ORDER BY g.updated_at DESC LIMIT 1""", p);
        var skills = new DashboardResponse.SkillsProgress(activeGoals == null ? 0 : activeGoals, goal.isEmpty() ? null : (String) goal.getFirst().get("title"),
                goal.isEmpty() ? null : ((Number) goal.getFirst().get("pct")).intValue(),
                goal.isEmpty() || goal.getFirst().get("projected_completion_date") == null ? null : goal.getFirst().get("projected_completion_date").toString(),
                countDemonstrated(p, "SKILL"));
        return new DashboardResponse.Progress(college, skills);
    }

    /** The next 14 days: exams and calendar events, at most 5 rows. */
    private List<DashboardResponse.UpcomingItem> upcoming(MapSqlParameterSource p) {
        return jdbc.query("""
                SELECT d, title, type, verification FROM (
                    SELECT exam_date AS d, name AS title, 'EXAM' AS type, verification_status AS verification FROM exams
                    WHERE user_id = :userId AND status = 'UPCOMING' AND exam_date BETWEEN CAST(:today AS date) AND CAST(:today AS date) + 14
                    UNION ALL
                    SELECT start_date, title, event_type, verification_status FROM academic_events
                    WHERE user_id = :userId AND start_date BETWEEN CAST(:today AS date) AND CAST(:today AS date) + 14 AND event_type NOT IN ('INTERNAL_EXAM', 'SEMESTER_EXAM')
                      AND exam_id IS NULL) x
                ORDER BY d, title LIMIT 5""", p, (rs, i) -> new DashboardResponse.UpcomingItem(rs.getDate("d").toString(), rs.getString("title"),
                rs.getString("type"), rs.getString("verification")));
    }

    private List<DashboardResponse.RecentItem> recent(MapSqlParameterSource p) {
        List<DashboardResponse.RecentItem> out = new ArrayList<>(jdbc.query("""
                SELECT s.completed_at AS at, s.session_type, s.score, s.max_score, coalesce(c.title, sub.name, 'practice') AS what
                FROM practice_sessions s LEFT JOIN concepts c ON c.id = s.concept_id LEFT JOIN subjects sub ON sub.id = s.subject_id
                WHERE s.user_id = :userId AND s.status = 'COMPLETED' ORDER BY s.completed_at DESC LIMIT 5""", p, (rs, i) -> {
            double max = rs.getDouble("max_score");
            String pct = max > 0 ? " — " + Math.round(100 * rs.getDouble("score") / max) + "%" : "";
            return new DashboardResponse.RecentItem(rs.getTimestamp("at").toInstant().toString(),
                    "Finished " + rs.getString("session_type").toLowerCase().replace('_', ' ') + ": " + rs.getString("what") + pct);
        }));
        out.addAll(jdbc.query("""
                SELECT i.completed_at AS at, i.title FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id
                WHERE r.user_id = :userId AND i.status = 'DONE' AND i.completed_at IS NOT NULL ORDER BY i.completed_at DESC LIMIT 5""", p,
                (rs, i) -> new DashboardResponse.RecentItem(rs.getTimestamp("at").toInstant().toString(), "Completed plan session: " + rs.getString("title"))));
        out.sort(Comparator.comparing(DashboardResponse.RecentItem::at).reversed());
        return out.stream().limit(5).toList();
    }

    /** One clear next step for a new student, never forcing academic setup before they can learn something. */
    static DashboardResponse.NextUp firstStep(User user) {
        if (!user.onboardingCompleted()) {
            return new DashboardResponse.NextUp("setup:onboarding", "Finish setting up (about 1 minute)",
                    "Tell us a little about yourself so suggestions fit you. Every step can be skipped.", 1,
                    new DashboardResponse.Action("OPEN_PAGE", "/app/onboarding"));
        }
        PrimaryIntent intent = user.primaryIntent() == null ? PrimaryIntent.BOTH : user.primaryIntent();
        return switch (intent) {
            case COLLEGE -> new DashboardResponse.NextUp("setup:college", "Set up your college semester",
                    "Add your programme and semester so we can organise your subjects and exams.", 5,
                    new DashboardResponse.Action("OPEN_PAGE", "/app/college"));
            case SKILLS -> new DashboardResponse.NextUp("setup:skills", "Create your first skill goal",
                    "Pick something you want to learn, like Python, and we'll build a roadmap.", 3,
                    new DashboardResponse.Action("OPEN_PAGE", "/app/skills"));
            case BOTH -> new DashboardResponse.NextUp("setup:both", "Start with your college semester",
                    "Set up College Learning first; your skill journey is one tap away in My Skills.", 5,
                    new DashboardResponse.Action("OPEN_PAGE", "/app/college"));
        };
    }

    private long countDemonstrated(MapSqlParameterSource p, String domain) {
        Long n = jdbc.queryForObject("""
                SELECT count(*) FROM concept_mastery
                WHERE user_id = :userId AND domain = :domain AND state IN ('DEMONSTRATED_UNDERSTANDING', 'MASTERED')""",
                new MapSqlParameterSource("userId", p.getValue("userId")).addValue("domain", domain), Long.class);
        return n == null ? 0 : n;
    }
}
