package com.smartstudy.mastery;

import static com.smartstudy.mastery.MasteryState.*;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The rule-based mastery engine of M.13: exponential moving average score, an {@link EnumMap} transition table and
 * spaced review. Pure: it changes the given {@link MasteryRow} and returns what happened, without touching the database.
 */
public final class MasteryEngine {
    private MasteryEngine() {}

    public static final double ALPHA = 0.3;
    public static final double ALPHA_CARELESS = 0.1;
    public static final double ALPHA_RETENTION = 0.4;

    /** Every transition the engine may make. Anything else is a bug and throws. */
    public static final Map<MasteryState, Set<MasteryState>> ALLOWED = new EnumMap<>(MasteryState.class);

    static {
        ALLOWED.put(NOT_STARTED, EnumSet.of(UPCOMING, CURRENTLY_LEARNING));
        ALLOWED.put(UPCOMING, EnumSet.of(CURRENTLY_LEARNING));
        ALLOWED.put(CURRENTLY_LEARNING, EnumSet.of(NEEDS_PRACTICE, DEMONSTRATED_UNDERSTANDING));
        ALLOWED.put(NEEDS_PRACTICE, EnumSet.of(CURRENTLY_LEARNING, DEMONSTRATED_UNDERSTANDING));
        ALLOWED.put(DEMONSTRATED_UNDERSTANDING, EnumSet.of(MASTERED, NEEDS_REVISION));
        ALLOWED.put(MASTERED, EnumSet.of(NEEDS_REVISION));
        ALLOWED.put(NEEDS_REVISION, EnumSet.of(DEMONSTRATED_UNDERSTANDING));
    }

    public record Result(MasteryState before, MasteryState after, double scoreBefore, double scoreAfter, String explanation) {
        public boolean stateChanged() {
            return before != after;
        }
    }

    public static Result apply(MasteryRow m, Evidence e) {
        MasteryState before = m.state;
        double scoreBefore = m.score;
        double alpha = e.retentionCheck() ? ALPHA_RETENTION : "CARELESS".equals(e.errorCategory()) ? ALPHA_CARELESS : ALPHA;
        m.score = round(clamp(m.score + alpha * (e.outcome() - m.score)));
        m.graded++;
        if (e.questionType() != null) {
            m.typesSeen.add(e.questionType());
        }
        if (e.application()) {
            if (e.correct()) {
                m.applicationSuccesses++;
            } else {
                m.applicationMisses++;
            }
        }
        if (e.newQuestion() && e.correct()) {
            m.newQuestionSuccesses++;
        }
        if (e.newDay()) {
            m.evidenceDays++;
        }
        m.consecutiveCorrect = e.correct() ? m.consecutiveCorrect + 1 : 0;
        m.consecutiveIncorrect = e.correct() ? 0 : m.consecutiveIncorrect + 1;
        m.lastErrorCategory = e.correct() ? null : e.errorCategory();
        m.lastEvidenceAt = e.at();

        // Spaced review bookkeeping.
        if (e.retentionCheck()) {
            if (e.correct()) {
                m.retentionPassedAt = e.at();
                m.reviewIntervalDays = SpacedReview.advance(m.reviewIntervalDays);
            } else {
                m.reviewIntervalDays = SpacedReview.reset();
            }
            m.nextReviewAt = e.at().plus(Duration.ofDays(m.reviewIntervalDays));
        } else if ("FORGOTTEN".equals(e.errorCategory())) {
            m.reviewIntervalDays = SpacedReview.reset();
            m.nextReviewAt = e.at().plus(Duration.ofDays(1));
        }

        String why = null;
        MasteryState next = m.state;
        switch (m.state) {
            case DEMONSTRATED_UNDERSTANDING, MASTERED -> {
                if (e.retentionCheck() && !e.correct()) {
                    next = NEEDS_REVISION;
                    why = "You missed a retention check, so this topic needs revision (next review in 1 day).";
                } else if ("FORGOTTEN".equals(e.errorCategory())) {
                    next = NEEDS_REVISION;
                    why = "You had not practised this for a while and missed a question, so it needs revision.";
                } else if (m.state == DEMONSTRATED_UNDERSTANDING && masteryReady(m)) {
                    next = MASTERED;
                    why = masteredWhy(m);
                }
            }
            case NEEDS_REVISION -> {
                if (e.correct() && (e.retentionCheck() || demonstratedReady(m))) {
                    next = DEMONSTRATED_UNDERSTANDING;
                    why = e.retentionCheck() ? "You passed the review, so the topic is back to understood."
                            : "You answered well again, so the topic is back to understood.";
                    if (m.nextReviewAt == null || !m.nextReviewAt.isAfter(e.at())) {
                        int interval = m.reviewIntervalDays == null ? SpacedReview.reset() : m.reviewIntervalDays;
                        m.nextReviewAt = e.at().plus(Duration.ofDays(interval));
                    }
                }
            }
            default -> {
                if (m.state == NOT_STARTED || m.state == UPCOMING) {
                    next = CURRENTLY_LEARNING;
                    why = "You answered your first question on this topic.";
                } else if (demonstratedReady(m)) {
                    next = DEMONSTRATED_UNDERSTANDING;
                    why = String.format("Score %d%% over %d answers, %s, and you solved a question you had never seen — understanding shown.",
                            pct(m.score), m.graded, m.applicationSuccesses > 0 ? "including an application question"
                                    : m.distinctTypes() + " question types");
                } else if ((m.graded >= 3 && m.score < 0.6) || applicationPattern(m)) {
                    if (m.state != NEEDS_PRACTICE) {
                        next = NEEDS_PRACTICE;
                        why = applicationPattern(m) ? "You understand the idea but keep missing application questions — more practice is needed."
                                : String.format("Score %d%% after %d answers — more practice is needed.", pct(m.score), m.graded);
                    }
                } else if (m.state == NEEDS_PRACTICE && m.score >= 0.6) {
                    next = CURRENTLY_LEARNING;
                    why = String.format("Your score rose to %d%%, so you are back on track.", pct(m.score));
                }
            }
        }
        transition(m, next, e.at());
        if (next == DEMONSTRATED_UNDERSTANDING && masteryReady(m)) {
            transition(m, MASTERED, e.at());
            why = why + " " + masteredWhy(m);
        }
        if (why == null) {
            why = String.format("Answer recorded (%s). Score %d%% → %d%%.", e.correct() ? "correct" : "incorrect", pct(scoreBefore), pct(m.score));
        }
        return new Result(before, m.state, scoreBefore, m.score, why);
    }

    /** A review whose date has passed sends an understood/mastered topic to NEEDS_REVISION. */
    public static Result dueReview(MasteryRow m, Instant now) {
        if (!STRONG.contains(m.state) || m.nextReviewAt == null || m.nextReviewAt.isAfter(now)) {
            return null;
        }
        MasteryState before = m.state;
        transition(m, NEEDS_REVISION, now);
        return new Result(before, NEEDS_REVISION, m.score, m.score, "A spaced review was due, so this topic is waiting for a short retention check.");
    }

    /** NOT_STARTED → UPCOMING when the topic appears in an active plan. */
    public static Result planned(MasteryRow m, Instant now) {
        if (m.state != NOT_STARTED) {
            return null;
        }
        transition(m, UPCOMING, now);
        return new Result(NOT_STARTED, UPCOMING, m.score, m.score, "This topic is in your plan.");
    }

    /** NOT_STARTED/UPCOMING → CURRENTLY_LEARNING when the student first opens the lesson. */
    public static Result lessonOpened(MasteryRow m, Instant now) {
        if (m.state != NOT_STARTED && m.state != UPCOMING) {
            return null;
        }
        MasteryState before = m.state;
        transition(m, CURRENTLY_LEARNING, now);
        return new Result(before, CURRENTLY_LEARNING, m.score, m.score, "You opened the lesson.");
    }

    static boolean demonstratedReady(MasteryRow m) {
        return m.score >= 0.75 && m.graded >= 4 && (m.distinctTypes() >= 2 || m.applicationSuccesses >= 1) && m.newQuestionSuccesses >= 1;
    }

    static boolean masteryReady(MasteryRow m) {
        return m.state == DEMONSTRATED_UNDERSTANDING && m.score >= 0.85 && m.retentionPassedAt != null && m.demonstratedAt != null
                && !m.retentionPassedAt.isBefore(m.demonstratedAt.plus(Duration.ofDays(7))) && m.applicationSuccesses >= 1
                && m.evidenceDays >= 2;
    }

    static boolean applicationPattern(MasteryRow m) {
        return m.applicationMisses >= 2 && m.applicationMisses > m.applicationSuccesses;
    }

    private static String masteredWhy(MasteryRow m) {
        return String.format("Mastered: score %d%%, a retention check passed at least 7 days after you first showed understanding, "
                + "an application question solved, and practice on %d different days.", pct(m.score), m.evidenceDays);
    }

    private static void transition(MasteryRow m, MasteryState next, Instant at) {
        if (next == m.state) {
            return;
        }
        if (!ALLOWED.get(m.state).contains(next)) {
            throw new IllegalStateException("Transition " + m.state + " → " + next + " is not allowed");
        }
        if (next == DEMONSTRATED_UNDERSTANDING && m.demonstratedAt == null) {
            m.demonstratedAt = at;
            m.reviewIntervalDays = SpacedReview.reset();
            m.nextReviewAt = at.plus(Duration.ofDays(1));
        }
        if (next == MASTERED) {
            m.masteredAt = at;
        }
        m.state = next;
    }

    static int pct(double v) {
        return (int) Math.round(v * 100);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double round(double v) {
        return Math.round(v * 1000) / 1000.0;
    }
}
