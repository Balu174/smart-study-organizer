package com.smartstudy.mastery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartstudy.mastery.AdaptationRules.Recent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AdaptiveRulesTest {

    static Recent ok() {
        return new Recent(true, 0, "NONE");
    }

    static Recent bad(String cat) {
        return new Recent(false, 0, cat);
    }

    @Test
    void stepUpAfterSixCorrectWithAtMostOneHint() {
        List<Recent> six = new ArrayList<>(List.of(ok(), ok(), ok(), ok(), ok(), new Recent(true, 1, "NONE")));
        assertThat(AdaptationRules.decide(six, false, null).decision()).isEqualTo("STEP_UP");
        six.set(0, new Recent(true, 1, "NONE"));
        assertThat(AdaptationRules.decide(six, false, null)).isNull();   // two hints
        assertThat(AdaptationRules.decide(six.subList(0, 5), false, null)).isNull();
    }

    @Test
    void stepDownAfterTwoWrongOrLowAccuracy() {
        assertThat(AdaptationRules.decide(List.of(bad("CONCEPTUAL"), bad("CARELESS"), ok()), false, null).decision()).isEqualTo("STEP_DOWN");
        var low = List.of(ok(), bad("CARELESS"), ok(), bad("CARELESS"), ok(), bad("CARELESS"));
        assertThat(AdaptationRules.decide(low, false, null).reasonCode()).isEqualTo("LOW_ACCURACY");
    }

    @Test
    void diagnosePrerequisiteOnlyWithAWeakRequiredPrerequisite() {
        var fails = List.of(bad("CONCEPTUAL"), bad("APPLICATION"), ok(), bad("CONCEPTUAL"));
        assertThat(AdaptationRules.decide(fails, true, null).decision()).isEqualTo("DIAGNOSE_PREREQUISITE");
        assertThat(AdaptationRules.decide(fails, false, null).decision()).isEqualTo("STEP_DOWN");
    }

    @Test
    void studentOverrideWins() {
        var six = List.of(ok(), ok(), ok(), ok(), ok(), ok());
        var d = AdaptationRules.decide(six, false, -1);
        assertThat(d.applied()).isFalse();
        assertThat(d.studentOverridden()).isTrue();
        var down = AdaptationRules.decide(List.of(bad("CONCEPTUAL"), bad("CONCEPTUAL")), false, 2);
        assertThat(down.applied()).isFalse();
        assertThat(AdaptationRules.paceFactor(-2)).isEqualTo(1.5);
        assertThat(AdaptationRules.paceFactor(2)).isEqualTo(0.7);
    }

    @Test
    void errorClassificationOrder() {
        // CARELESS needs high recent accuracy.
        assertThat(ErrorClassifier.classify(new ErrorClassifier.Input(false, MasteryState.CURRENTLY_LEARNING, 1L, 5, 5, "CARELESS", "UNDERSTAND", true, 0)))
                .isEqualTo("CARELESS");
        assertThat(ErrorClassifier.classify(new ErrorClassifier.Input(false, MasteryState.CURRENTLY_LEARNING, 1L, 1, 5, "CARELESS", "RECALL", false, 0)))
                .isEqualTo("CONCEPTUAL");
        assertThat(ErrorClassifier.classify(new ErrorClassifier.Input(false, MasteryState.CURRENTLY_LEARNING, 1L, 2, 5, "UNKNOWN", "APPLY", true, 0)))
                .isEqualTo("APPLICATION");
        assertThat(ErrorClassifier.classify(new ErrorClassifier.Input(false, MasteryState.CURRENTLY_LEARNING, 1L, 3, 5, "UNKNOWN", "UNDERSTAND", false, 0)))
                .isEqualTo("NEEDS_PRACTICE");
        assertThat(ErrorClassifier.classify(new ErrorClassifier.Input(true, MasteryState.MASTERED, 30L, 0, 0, "NONE", "RECALL", false, 0)))
                .isEqualTo("NONE");
    }

    @Test
    void graphRejectsCyclesAndOrdersTopologically() {
        UUID vars = UUID.randomUUID(), cond = UUID.randomUUID(), loops = UUID.randomUUID(), nested = UUID.randomUUID();
        DependencyGraph g = new DependencyGraph(List.of(nested, loops, cond, vars));
        assertThat(g.addEdge(nested, loops)).isTrue();
        assertThat(g.addEdge(loops, cond)).isTrue();
        assertThat(g.addEdge(cond, vars)).isTrue();
        assertThat(g.addEdge(vars, nested)).isFalse();   // would close a cycle
        assertThat(g.addEdge(loops, loops)).isFalse();
        assertThat(g.hasCycle()).isFalse();
        assertThat(g.topologicalOrder()).containsExactly(vars, cond, loops, nested);
        assertThat(g.ancestors(nested)).containsExactly(loops, cond, vars);
        assertThat(g.descendants(cond)).containsExactly(loops, nested);
        assertThat(g.frontier(Map.of(vars, MasteryState.MASTERED, cond, MasteryState.NEEDS_PRACTICE))).containsExactly(cond);
    }

    @Test
    void cycleInLoadedDataIsDetected() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        DependencyGraph g = new DependencyGraph(List.of(a, b));
        g.addEdge(a, b);
        assertThat(g.hasCycle()).isFalse();
        assertThat(g.wouldCreateCycle(b, a)).isTrue();
        assertThatThrownBy(() -> new DependencyGraph(List.of()).topologicalOrder().get(0)).isInstanceOf(IndexOutOfBoundsException.class);
    }
}
