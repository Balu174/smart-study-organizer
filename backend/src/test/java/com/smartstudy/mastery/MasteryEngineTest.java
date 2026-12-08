package com.smartstudy.mastery;

import static com.smartstudy.mastery.MasteryState.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MasteryEngineTest {

    static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    static MasteryRow row() {
        return MasteryRow.fresh(UUID.randomUUID(), UUID.randomUUID(), "SKILL");
    }

    static Evidence ev(boolean correct, String type, boolean application, boolean newQ, Instant at, boolean newDay) {
        return new Evidence(correct ? 1.0 : 0.0, correct, type, application, newQ, false, correct ? "NONE" : "CONCEPTUAL", newDay, at);
    }

    @Test
    void hintWeightedOutcomes() {
        assertThat(Outcomes.of("MCQ", true, 0, false, 1, 1)).isEqualTo(1.0);
        assertThat(Outcomes.of("MCQ", true, 1, false, 1, 1)).isEqualTo(0.7);
        assertThat(Outcomes.of("MCQ", true, 2, false, 1, 1)).isEqualTo(0.45);
        assertThat(Outcomes.of("MCQ", true, 3, true, 1, 1)).isEqualTo(0.2);
        assertThat(Outcomes.of("MCQ", false, 0, false, 0, 1)).isEqualTo(0.0);
        assertThat(Outcomes.of("SHORT_ANSWER", false, 0, false, 3, 5)).isEqualTo(0.6);
    }

    @Test
    void onePerfectQuizIsNeverMastered() {
        MasteryRow m = row();
        String[] types = {"MCQ", "NUMERICAL", "MCQ", "FILL_BLANK", "MCQ", "TRUE_FALSE", "MCQ", "NUMERICAL", "MCQ", "MCQ"};
        for (int i = 0; i < types.length; i++) {
            MasteryEngine.apply(m, ev(true, types[i], i == 3, true, T0.plusSeconds(i * 60), i == 0));
        }
        assertThat(m.state).isEqualTo(DEMONSTRATED_UNDERSTANDING);
        assertThat(m.score).isGreaterThan(0.9);
        assertThat(m.demonstratedAt).isNotNull();
        assertThat(m.nextReviewAt).isEqualTo(m.demonstratedAt.plus(Duration.ofDays(1)));
    }

    @Test
    void masteryNeedsARetentionCheckSevenDaysLaterAndTwoDays() {
        MasteryRow m = row();
        for (int i = 0; i < 6; i++) {
            MasteryEngine.apply(m, ev(true, i % 2 == 0 ? "MCQ" : "CODE", i == 2, true, T0.plusSeconds(i), i == 0));
        }
        assertThat(m.state).isEqualTo(DEMONSTRATED_UNDERSTANDING);
        // Retention check after 3 days passes but is too early for MASTERED.
        Evidence early = new Evidence(1, true, "MCQ", false, false, true, "NONE", true, T0.plus(Duration.ofDays(3)));
        MasteryEngine.apply(m, early);
        assertThat(m.state).isEqualTo(DEMONSTRATED_UNDERSTANDING);
        assertThat(m.reviewIntervalDays).isEqualTo(3);
        Evidence later = new Evidence(1, true, "MCQ", false, false, true, "NONE", true, T0.plus(Duration.ofDays(8)));
        var r = MasteryEngine.apply(m, later);
        assertThat(m.state).isEqualTo(MASTERED);
        assertThat(r.explanation()).contains("retention check");
        assertThat(m.reviewIntervalDays).isEqualTo(7);
    }

    @Test
    void failedRetentionCheckSendsMasteredBackToRevision() {
        MasteryRow m = row();
        m.state = MASTERED;
        m.score = 0.9;
        m.reviewIntervalDays = 14;
        var r = MasteryEngine.apply(m, new Evidence(0, false, "MCQ", false, false, true, "FORGOTTEN", true, T0));
        assertThat(m.state).isEqualTo(NEEDS_REVISION);
        assertThat(m.reviewIntervalDays).isEqualTo(1);
        assertThat(m.score).isEqualTo(0.54);   // α = 0.4 for retention checks
        assertThat(r.explanation()).contains("retention check");
    }

    @Test
    void forgettingPath() {
        MasteryRow m = row();
        m.state = DEMONSTRATED_UNDERSTANDING;
        m.score = 0.8;
        m.lastEvidenceAt = T0;
        String category = ErrorClassifier.classify(new ErrorClassifier.Input(false, m.state, 9L, 4, 5, "CONCEPTUAL", "UNDERSTAND", true, 0));
        assertThat(category).isEqualTo("FORGOTTEN");
        MasteryEngine.apply(m, new Evidence(0, false, "MCQ", false, false, false, category, true, T0.plus(Duration.ofDays(9))));
        assertThat(m.state).isEqualTo(NEEDS_REVISION);
        assertThat(m.nextReviewAt).isEqualTo(T0.plus(Duration.ofDays(10)));
        // A passed review brings it back.
        MasteryEngine.apply(m, new Evidence(1, true, "MCQ", false, false, true, "NONE", true, T0.plus(Duration.ofDays(10))));
        assertThat(m.state).isEqualTo(DEMONSTRATED_UNDERSTANDING);
    }

    @Test
    void dueReviewMovesToRevision() {
        MasteryRow m = row();
        m.state = DEMONSTRATED_UNDERSTANDING;
        m.nextReviewAt = T0;
        assertThat(MasteryEngine.dueReview(m, T0.minusSeconds(1))).isNull();
        assertThat(MasteryEngine.dueReview(m, T0).after()).isEqualTo(NEEDS_REVISION);
    }

    @Test
    void carelessMissesBarelyMoveTheScore() {
        MasteryRow a = row();
        a.state = CURRENTLY_LEARNING;
        a.score = 0.9;
        MasteryEngine.apply(a, new Evidence(0, false, "MCQ", false, false, false, "CARELESS", false, T0));
        MasteryRow b = row();
        b.state = CURRENTLY_LEARNING;
        b.score = 0.9;
        MasteryEngine.apply(b, new Evidence(0, false, "MCQ", false, false, false, "CONCEPTUAL", false, T0));
        assertThat(a.score).isEqualTo(0.81);
        assertThat(b.score).isEqualTo(0.63);
    }

    @Test
    void lowScoreAfterThreeAnswersNeedsPracticeAndRecovers() {
        MasteryRow m = row();
        for (int i = 0; i < 3; i++) {
            MasteryEngine.apply(m, ev(false, "MCQ", false, true, T0.plusSeconds(i), false));
        }
        assertThat(m.state).isEqualTo(NEEDS_PRACTICE);
        for (int i = 0; i < 3; i++) {
            MasteryEngine.apply(m, ev(true, "MCQ", false, false, T0.plusSeconds(10 + i), false));
        }
        assertThat(m.state).isEqualTo(CURRENTLY_LEARNING);
    }

    @Test
    void everyStateChangeHasAnExplanation() {
        MasteryRow m = row();
        for (int i = 0; i < 8; i++) {
            var r = MasteryEngine.apply(m, ev(i % 3 != 0, i % 2 == 0 ? "MCQ" : "CODE", i == 4, true, T0.plusSeconds(i), i == 0));
            assertThat(r.explanation()).isNotBlank();
        }
        assertThat(MasteryEngine.planned(row(), T0).explanation()).isNotBlank();
        assertThat(MasteryEngine.lessonOpened(row(), T0).after()).isEqualTo(CURRENTLY_LEARNING);
    }

    @ParameterizedTest
    @EnumSource(MasteryState.class)
    void transitionTableIsExhaustive(MasteryState from) {
        assertThat(MasteryEngine.ALLOWED).containsKey(from);
        for (MasteryState to : MasteryState.values()) {
            MasteryRow m = row();
            m.state = from;
            boolean allowed = MasteryEngine.ALLOWED.get(from).contains(to);
            if (to == from) {
                continue;
            }
            // MASTERED is only reachable from DEMONSTRATED (or via it), so one quiz can never produce it.
            if (to == MASTERED) {
                assertThat(allowed).isEqualTo(from == DEMONSTRATED_UNDERSTANDING);
            }
            if (to == NOT_STARTED) {
                assertThat(allowed).isFalse();
            }
        }
        assertThat(EnumSet.copyOf(MasteryEngine.ALLOWED.get(MASTERED))).containsExactly(NEEDS_REVISION);
    }

    @Test
    void illegalTransitionThrows() {
        MasteryRow m = row();
        m.state = MASTERED;
        m.nextReviewAt = T0;
        // dueReview is legal; planned() on a mastered row does nothing.
        assertThat(MasteryEngine.planned(m, T0)).isNull();
        m.state = NOT_STARTED;
        m.nextReviewAt = T0;
        assertThat(MasteryEngine.dueReview(m, T0)).isNull();
        assertThatThrownBy(() -> {
            MasteryRow x = row();
            x.state = NOT_STARTED;
            java.lang.reflect.Method t = MasteryEngine.class.getDeclaredMethod("transition", MasteryRow.class, MasteryState.class, Instant.class);
            t.setAccessible(true);
            try {
                t.invoke(null, x, MASTERED, T0);
            } catch (java.lang.reflect.InvocationTargetException e) {
                throw e.getCause();
            }
        }).isInstanceOf(IllegalStateException.class);
    }
}
