package com.smartstudy.motivation;

import com.smartstudy.common.time.UserTimeService;
import com.smartstudy.mastery.MasteryChangedEvent;
import com.smartstudy.mastery.MasteryState;
import com.smartstudy.practice.AttemptGradedEvent;
import com.smartstudy.user.service.UserCalendar;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Turns real learning events into XP, streak credit and badges (M.18). It runs after the learning change has
 * been committed, in its own transaction, so a problem here can never undo or block a student's answer.
 * Only the events below count: logging in, opening a lesson or watching a video publishes nothing.
 */
@Component
public class MotivationListener {

    private static final Logger log = LoggerFactory.getLogger(MotivationListener.class);

    private final MotivationService motivation;
    private final XpService xp;
    private final NamedParameterJdbcTemplate jdbc;
    private final UserCalendar calendar;
    private final UserTimeService time;

    public MotivationListener(MotivationService motivation, XpService xp, NamedParameterJdbcTemplate jdbc, UserCalendar calendar,
                              UserTimeService time) {
        this.motivation = motivation;
        this.xp = xp;
        this.jdbc = jdbc;
        this.calendar = calendar;
        this.time = time;
    }

    // ---------------------------------------------------------------- graded answers

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onAttempt(AttemptGradedEvent e) {
        try {
            handleAttempt(e);
        } catch (RuntimeException ex) {
            log.warn("Motivation update for attempt {} failed: {}", e.attemptId(), ex.toString());
        }
    }

    void handleAttempt(AttemptGradedEvent e) {
        if (e.solutionViewed()) {
            return; // the answer was shown first: no XP and no streak credit
        }
        UUID userId = e.userId();
        String tz = calendar.timezone(userId);
        Map<String, Object> q = jdbc.queryForMap("""
                SELECT q.question_type AS type, q.difficulty, s.domain,
                       (SELECT least(coalesce(a.time_spent_ms, 0), 600000) FROM attempts a WHERE a.id = :a) AS ms
                FROM questions q, practice_sessions s WHERE q.id = :q AND s.id = :s""",
                new MapSqlParameterSource("q", e.questionId()).addValue("s", e.sessionId()).addValue("a", e.attemptId()));
        String domain = (String) q.get("domain");
        String type = (String) q.get("type");
        Integer difficulty = (Integer) q.get("difficulty");
        int minutes = (int) Math.ceil(((Number) q.get("ms")).doubleValue() / 60000.0);
        boolean written = "SHORT_ANSWER".equals(type) || "LONG_ANSWER".equals(type);
        int actions = 0;
        if ("LESSON_CHECK".equals(e.sessionType()) && e.correct()) {
            actions++;
        }
        if (written) {
            actions++;
            xp.award(userId, tz, 15, "WRITTEN_ANSWER", "ATTEMPT", e.attemptId(), domain, e.questionId(), false);
        }
        if (e.correct() && !written && !xp.answeredRecently(userId, e.questionId())) {
            xp.award(userId, tz, XpService.practiceAmount(difficulty), "PRACTICE_CORRECT", "ATTEMPT", e.attemptId(), domain,
                    e.questionId(), true);
            awardImprovement(e, tz, domain);
        }
        motivation.record(userId, new MotivationService.Credit(domain, actions, 1, minutes, 1));
    }

    /** +10 once per concept per day when a concept the student got wrong earlier is now answered correctly. */
    private void awardImprovement(AttemptGradedEvent e, String tz, String domain) {
        for (UUID concept : e.conceptIds()) {
            Integer earlierMistakes = jdbc.queryForObject("""
                    SELECT count(*)::int FROM attempts a JOIN question_concepts qc ON qc.question_id = a.question_id
                    WHERE a.user_id = :u AND qc.concept_id = :c AND a.submitted AND a.is_correct = false AND a.id <> :a""",
                    new MapSqlParameterSource("u", e.userId()).addValue("c", concept).addValue("a", e.attemptId()), Integer.class);
            if (earlierMistakes != null && earlierMistakes > 0) {
                String day = time.today(tz).toString();
                xp.award(e.userId(), tz, 10, "IMPROVEMENT", "CONCEPT_" + day, concept, domain, null, true);
            }
        }
    }

    // ---------------------------------------------------------------- mastery changes

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onMastery(MasteryChangedEvent e) {
        try {
            String tz = calendar.timezone(e.userId());
            String domain = jdbc.query("SELECT domain FROM concepts WHERE id = :c", Map.of("c", e.conceptId()),
                    (rs, i) -> rs.getString(1)).stream().findFirst().orElse(null);
            if (e.after() == MasteryState.DEMONSTRATED_UNDERSTANDING) {
                xp.award(e.userId(), tz, 25, "CONCEPT_DEMONSTRATED", "CONCEPT", e.conceptId(), domain, null, false);
            } else if (e.after() == MasteryState.MASTERED) {
                xp.award(e.userId(), tz, 50, "CONCEPT_MASTERED", "CONCEPT", e.conceptId(), domain, null, false);
            }
            if (e.before() == MasteryState.NEEDS_REVISION && e.after() != MasteryState.NEEDS_REVISION) {
                xp.award(e.userId(), tz, 10, "REVISION_DONE", "CONCEPT_" + time.today(tz), e.conceptId(), domain, null, false);
            }
        } catch (RuntimeException ex) {
            log.warn("Motivation update for mastery change failed: {}", ex.toString());
        }
    }

    // ---------------------------------------------------------------- other learning actions

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onAction(LearningActionEvent e) {
        try {
            handleAction(e);
        } catch (RuntimeException ex) {
            log.warn("Motivation update for {} failed: {}", e.kind(), ex.toString());
        }
    }

    void handleAction(LearningActionEvent e) {
        UUID userId = e.userId();
        String tz = calendar.timezone(userId);
        switch (e.kind()) {
            case "SESSION_COMPLETED" -> {
                Integer answered = jdbc.queryForObject("""
                        SELECT count(*)::int FROM attempts WHERE session_id = :s AND submitted""", Map.of("s", e.sourceId()), Integer.class);
                Integer planned = jdbc.queryForObject("SELECT cardinality(question_ids) FROM practice_sessions WHERE id = :s",
                        Map.of("s", e.sourceId()), Integer.class);
                int a = answered == null ? 0 : answered;
                int total = planned == null ? 0 : planned;
                if (a == 0 || a < (total + 1) / 2) {
                    return; // finishing an empty or mostly empty session earns nothing
                }
                int amount = switch (e.detail()) {
                    case "MOCK_EXAM" -> 40;
                    case "QUIZ", "DIAGNOSTIC", "RETENTION_CHECK", "PYQ_PRACTICE" -> 20;
                    default -> 0;
                };
                if (amount > 0) {
                    xp.award(userId, tz, amount, "SESSION_" + e.detail(), "SESSION", e.sourceId(), e.domain(), null, false);
                }
                if ("RETENTION_CHECK".equals(e.detail())) {
                    motivation.record(userId, new MotivationService.Credit(e.domain(), 1, 0, 0, 0));
                } else {
                    motivation.record(userId, new MotivationService.Credit(e.domain(), 0, 0, 0, 0));
                }
            }
            case "PLAN_ITEM_DONE" -> {
                // Counts only with evidence: a graded answer on the item's concept in the last 24 hours.
                Integer evidence = e.conceptId() == null ? 0 : jdbc.queryForObject("""
                        SELECT count(*)::int FROM attempts a JOIN question_concepts qc ON qc.question_id = a.question_id
                        WHERE a.user_id = :u AND qc.concept_id = :c AND a.submitted AND a.created_at > now() - interval '24 hours'""",
                        new MapSqlParameterSource("u", userId).addValue("c", e.conceptId()), Integer.class);
                boolean hasEvidence = evidence != null && evidence > 0;
                motivation.record(userId, new MotivationService.Credit(e.domain(), hasEvidence ? 1 : 0, 0, 0, 1));
            }
            case "MILESTONE_COMPLETED" -> {
                xp.award(userId, tz, 40, "MILESTONE", "MILESTONE", e.sourceId(), "SKILL", null, false);
                motivation.record(userId, new MotivationService.Credit("SKILL", 1, 0, 0, 1));
            }
            case "GOAL_COMPLETED" -> {
                xp.award(userId, tz, 100, "GOAL_COMPLETED", "GOAL", e.sourceId(), "SKILL", null, false);
                motivation.record(userId, new MotivationService.Credit("SKILL", 0, 0, 0, 0));
            }
            case "GAP_RESOLVED" -> motivation.record(userId, new MotivationService.Credit(e.domain(), 1, 0, 0, 0));
            default -> { }
        }
    }
}
