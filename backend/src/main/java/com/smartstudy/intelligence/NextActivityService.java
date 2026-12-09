package com.smartstudy.intelligence;

import com.smartstudy.intelligence.DashboardResponse.Action;
import com.smartstudy.intelligence.NextActivityRanker.Candidate;
import com.smartstudy.intelligence.NextActivityRanker.ItemAction;
import com.smartstudy.user.model.UserPreferences;
import com.smartstudy.user.service.UserCalendar;
import com.smartstudy.user.service.UserService;
import java.sql.Date;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Central student intelligence (M.19): gathers everything the student could do next from every part of the app,
 * scores it with {@link NextActivityRanker} and remembers pin / snooze / skip choices. Each item carries a reason.
 */
@Service
public class NextActivityService {

    private final NamedParameterJdbcTemplate jdbc;
    private final UserService users;
    private final UserCalendar calendar;

    public NextActivityService(NamedParameterJdbcTemplate jdbc, UserService users, UserCalendar calendar) {
        this.jdbc = jdbc;
        this.users = users;
        this.calendar = calendar;
    }

    public record Plan(NextActivityRanker.Result result, boolean examSoon, long daysToNextExam, boolean skillsPaused) {}

    public Plan plan(UUID userId) {
        LocalDate today = calendar.today(userId);
        UserPreferences prefs = users.preferences(userId);
        MapSqlParameterSource p = new MapSqlParameterSource("u", userId).addValue("today", Date.valueOf(today));
        List<Candidate> cands = new ArrayList<>();
        cands.addAll(planItems(p, today));
        cands.addAll(deadlines(p, today));
        cands.addAll(examsWithoutPlan(p, today));
        cands.addAll(reviews(p, today));
        cands.addAll(gaps(p));
        cands.addAll(needsPractice(p));
        cands.addAll(skillItems(p, today));
        if (!prefs.skillsPaused()) {
            cands.addAll(connections(p));
            cands.addAll(exploreTracks(p));
        }
        List<Long> exam = jdbc.query("""
                SELECT min(exam_date) FROM exams WHERE user_id = :u AND status = 'UPCOMING' AND exam_date >= :today""", p,
                (rs, i) -> rs.getDate(1) == null ? null : ChronoUnit.DAYS.between(today, rs.getDate(1).toLocalDate()));
        long days = exam.isEmpty() || exam.getFirst() == null ? Long.MAX_VALUE : exam.getFirst();
        Map<String, ItemAction> actions = new HashMap<>();
        jdbc.query("SELECT item_ref, action, until_date FROM dashboard_item_actions WHERE user_id = :u", p, rs -> {
            Date until = rs.getDate("until_date");
            actions.put(rs.getString("item_ref"), new ItemAction(rs.getString("action"), until == null ? null : until.toLocalDate()));
        });
        boolean soon = days <= 7;
        var result = NextActivityRanker.rank(cands, actions, new NextActivityRanker.Settings(prefs.sectionBalance(), prefs.skillsPaused(), soon, today));
        return new Plan(result, soon, days, prefs.skillsPaused());
    }

    // ---------------------------------------------------------------- actions

    public void act(UUID userId, String ref, String action, Integer days) {
        LocalDate today = calendar.today(userId);
        LocalDate until = switch (action) {
            case "SKIP" -> today.plusDays(1);
            case "SNOOZE" -> today.plusDays(Math.max(1, Math.min(14, days == null ? 3 : days)));
            default -> null;
        };
        jdbc.update("""
                INSERT INTO dashboard_item_actions (user_id, item_ref, action, until_date) VALUES (:u, :r, :a, :d)
                ON CONFLICT (user_id, item_ref) DO UPDATE SET action = :a, until_date = :d, created_at = now()""",
                new MapSqlParameterSource("u", userId).addValue("r", ref).addValue("a", action).addValue("d", until == null ? null : Date.valueOf(until)));
    }

    public void clear(UUID userId, String ref) {
        jdbc.update("DELETE FROM dashboard_item_actions WHERE user_id = :u AND item_ref = :r", Map.of("u", userId, "r", ref));
    }

    // ---------------------------------------------------------------- candidate sources

    private List<Candidate> planItems(MapSqlParameterSource p, LocalDate today) {
        return jdbc.query("""
                SELECT i.id, i.title, i.scheduled_date, i.estimated_minutes, i.priority, i.activity_type, i.status, r.exam_id, e.name AS exam_name,
                       e.exam_date, coalesce(m.mastery_score, 0) AS mastery
                FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id AND r.status = 'ACTIVE' AND r.domain = 'ACADEMIC'
                JOIN exams e ON e.id = r.exam_id AND e.status = 'UPCOMING'
                LEFT JOIN concept_mastery m ON m.concept_id = i.concept_id AND m.user_id = r.user_id
                WHERE r.user_id = :u AND i.status IN ('PENDING', 'IN_PROGRESS', 'MISSED') AND i.scheduled_date <= :today
                ORDER BY i.scheduled_date, i.order_index LIMIT 20""", p, (rs, i) -> {
            LocalDate scheduled = rs.getDate("scheduled_date").toLocalDate();
            long examDays = ChronoUnit.DAYS.between(today, rs.getDate("exam_date").toLocalDate());
            boolean overdue = scheduled.isBefore(today);
            double urgency = Math.min(1.0, NextActivityRanker.urgencyForDays(examDays) + (overdue ? 0.1 : 0));
            double importance = switch (rs.getString("priority")) {
                case "MUST" -> 1.0;
                case "SHOULD" -> 0.75;
                default -> 0.4;
            };
            boolean must = !overdue || examDays <= 7;
            String lane = "REVISION".equals(rs.getString("activity_type")) ? "SHOULD" : must ? "MUST" : "SHOULD";
            String reason = (overdue ? "Planned for " + scheduled + " and still open" : "Planned for today") + " in your " + rs.getString("exam_name")
                    + " plan" + (examDays <= 14 ? " (exam in " + examDays + (examDays == 1 ? " day)" : " days)") : "");
            return new Candidate("plan:" + rs.getString("id"), "ACADEMIC", lane, rs.getString("title"), reason, rs.getInt("estimated_minutes"),
                    new Action("OPEN_PAGE", "/app/college/exams/" + rs.getString("exam_id") + "/plan"), urgency, importance,
                    1 - rs.getDouble("mastery"));
        });
    }

    /** An exam in the next 30 days that has no active study plan yet (found in the Phase 7 review of the demo dashboard). */
    private List<Candidate> examsWithoutPlan(MapSqlParameterSource p, LocalDate today) {
        return jdbc.query("""
                SELECT e.id, e.name, e.exam_date FROM exams e
                WHERE e.user_id = :u AND e.status = 'UPCOMING' AND e.exam_date BETWEEN CAST(:today AS date) AND CAST(:today AS date) + 30
                  AND NOT EXISTS (SELECT 1 FROM roadmaps r WHERE r.user_id = :u AND r.exam_id = e.id AND r.status = 'ACTIVE')
                ORDER BY e.exam_date LIMIT 3""", p, (rs, i) -> {
            long days = ChronoUnit.DAYS.between(today, rs.getDate("exam_date").toLocalDate());
            return new Candidate("examplan:" + rs.getString("id"), "ACADEMIC", days <= 14 ? "MUST" : "SHOULD",
                    "Make a study plan for " + rs.getString("name"),
                    (days == 0 ? "The exam is today" : "The exam is in " + days + (days == 1 ? " day" : " days")) + " and has no study plan yet",
                    10, new Action("OPEN_PAGE", "/app/college/exams/" + rs.getString("id") + "/plan"),
                    NextActivityRanker.urgencyForDays(days), 0.95, 1.0);
        });
    }

    private List<Candidate> deadlines(MapSqlParameterSource p, LocalDate today) {
        return jdbc.query("""
                SELECT id, title, start_date, event_type FROM academic_events
                WHERE user_id = :u AND event_type IN ('ASSIGNMENT_DUE', 'PRACTICAL_DUE') AND start_date BETWEEN CAST(:today AS date) AND CAST(:today AS date) + 3
                ORDER BY start_date LIMIT 5""", p, (rs, i) -> {
            long days = ChronoUnit.DAYS.between(today, rs.getDate("start_date").toLocalDate());
            return new Candidate("event:" + rs.getString("id"), "ACADEMIC", "MUST", rs.getString("title"),
                    days == 0 ? "Due today" : "Due in " + days + (days == 1 ? " day" : " days"), 30,
                    new Action("OPEN_PAGE", "/app/college/calendar"), NextActivityRanker.urgencyForDays(days), 0.9, 0.7);
        });
    }

    private List<Candidate> reviews(MapSqlParameterSource p, LocalDate today) {
        return jdbc.query("""
                SELECT c.id, c.title, m.domain, m.mastery_score, m.next_review_at FROM concept_mastery m JOIN concepts c ON c.id = m.concept_id
                WHERE m.user_id = :u AND (m.state = 'NEEDS_REVISION'
                    OR (m.state IN ('DEMONSTRATED_UNDERSTANDING', 'MASTERED') AND m.next_review_at <= now()))
                ORDER BY m.next_review_at NULLS FIRST LIMIT 5""", p, (rs, i) -> new Candidate("review:" + rs.getString("id"), rs.getString("domain"),
                "SHOULD", "Review: " + rs.getString("title"), "A spaced review is due — a short retention check keeps it fresh.", 5,
                new Action("OPEN_PAGE", "/app/learn/" + rs.getString("id") + "/practice?type=RETENTION_CHECK"), 0.7, 0.7,
                Math.max(0.3, 1 - rs.getDouble("mastery_score"))));
    }

    private List<Candidate> gaps(MapSqlParameterSource p) {
        return jdbc.query("""
                SELECT g.id, c.title, c.domain FROM gap_diagnoses g JOIN concepts c ON c.id = g.target_concept_id
                WHERE g.user_id = :u AND g.status IN ('IN_PROGRESS', 'GAP_FOUND') ORDER BY g.updated_at DESC LIMIT 3""", p,
                (rs, i) -> new Candidate("gap:" + rs.getString("id"), rs.getString("domain"), "SHOULD",
                        "Finish your gap check: " + rs.getString("title"), "You started finding what is blocking this topic.", 10,
                        new Action("OPEN_PAGE", "/app/gaps/" + rs.getString("id")), 0.8, 0.8, 0.8));
    }

    private List<Candidate> needsPractice(MapSqlParameterSource p) {
        return jdbc.query("""
                SELECT c.id, c.title, m.domain, m.mastery_score FROM concept_mastery m JOIN concepts c ON c.id = m.concept_id
                WHERE m.user_id = :u AND m.state = 'NEEDS_PRACTICE' ORDER BY m.updated_at DESC LIMIT 5""", p,
                (rs, i) -> new Candidate("practice:" + rs.getString("id"), rs.getString("domain"), "SHOULD",
                        "Practise: " + rs.getString("title"), "Your recent answers show this topic needs a little more practice.", 15,
                        new Action("OPEN_PAGE", "/app/learn/" + rs.getString("id") + "/practice"), 0.5, 0.6, 1 - rs.getDouble("mastery_score")));
    }

    /** Next unfinished items of the student's skill roadmaps (optional ones go to EXPLORE). */
    private List<Candidate> skillItems(MapSqlParameterSource p, LocalDate today) {
        return jdbc.query("""
                SELECT i.id, i.title, i.scheduled_date, i.estimated_minutes, i.priority, i.activity_type, i.concept_id, r.goal_id, g.title AS goal_title
                FROM roadmap_items i JOIN roadmaps r ON r.id = i.roadmap_id AND r.status = 'ACTIVE' AND r.domain = 'SKILL'
                JOIN learning_goals g ON g.id = r.goal_id AND g.status = 'ACTIVE'
                WHERE r.user_id = :u AND i.status IN ('PENDING', 'IN_PROGRESS', 'MISSED')
                ORDER BY i.scheduled_date NULLS LAST, i.order_index LIMIT 8""", p, (rs, i) -> {
            java.sql.Date d = rs.getDate("scheduled_date");
            long days = d == null ? 14 : ChronoUnit.DAYS.between(today, d.toLocalDate());
            boolean optional = "EXPLORATION".equals(rs.getString("activity_type")) || "OPTIONAL".equals(rs.getString("priority"));
            String path = rs.getString("concept_id") != null ? "/app/learn/" + rs.getString("concept_id") : "/app/skills/goals/" + rs.getString("goal_id");
            String reason = "Next on your \"" + rs.getString("goal_title") + "\" roadmap" + (d != null && days < 0 ? " (planned earlier)" : "");
            return new Candidate("skill:" + rs.getString("id"), "SKILL", optional ? "EXPLORE" : "SHOULD", rs.getString("title"), reason,
                    rs.getInt("estimated_minutes"), new Action("OPEN_PAGE", path), Math.max(0.3, NextActivityRanker.urgencyForDays(Math.max(0, days)) * 0.9),
                    optional ? 0.45 : 0.7, 0.7);
        });
    }

    /** "Connect your learning" cards: curated links between the student's college subjects and skill tracks. */
    private List<Candidate> connections(MapSqlParameterSource p) {
        return jdbc.query("""
                SELECT DISTINCT ON (cc.id) cc.id, cc.rationale, s.name AS subject, t.id AS track_id, t.title AS track
                FROM concept_connections cc JOIN skill_tracks t ON t.id = cc.skill_track_id AND t.curated
                JOIN subjects s ON s.subject_category = cc.academic_subject_category
                JOIN academic_profile_curricula apc ON apc.curriculum_id = s.curriculum_id
                JOIN academic_profiles ap ON ap.id = apc.academic_profile_id AND ap.user_id = :u AND ap.active
                WHERE cc.source = 'CURATED' AND NOT EXISTS (SELECT 1 FROM learning_goals g WHERE g.user_id = :u AND g.skill_track_id = t.id)
                ORDER BY cc.id LIMIT 2""", p, (rs, i) -> new Candidate("connect:" + rs.getString("id"), "SKILL", "EXPLORE",
                "Connect your learning: " + rs.getString("subject") + " → " + rs.getString("track"), rs.getString("rationale"), 10,
                new Action("OPEN_PAGE", "/app/skills/tracks/" + rs.getString("track_id")), 0.4, 0.45, 0.8));
    }

    /** With no skill goal yet, offer a gentle way in. */
    private List<Candidate> exploreTracks(MapSqlParameterSource p) {
        Long goals = jdbc.queryForObject("SELECT count(*) FROM learning_goals WHERE user_id = :u AND status = 'ACTIVE'", p, Long.class);
        if (goals != null && goals > 0) {
            return List.of();
        }
        return List.of(new Candidate("explore:tracks", "SKILL", "EXPLORE", "Explore a skill you're curious about",
                "You have no skill goal yet. Browse starter tracks, no commitment.", 10, new Action("OPEN_PAGE", "/app/skills/explore"), 0.3, 0.45, 0.8));
    }
}
