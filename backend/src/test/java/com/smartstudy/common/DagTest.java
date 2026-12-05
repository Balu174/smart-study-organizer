package com.smartstudy.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartstudy.common.graph.Dag;
import com.smartstudy.common.graph.Dag.Edge;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;

class DagTest {

    // "loops" needs "variables"; "functions" needs "loops".
    private final List<Edge<String>> edges = List.of(new Edge<>("loops", "variables"), new Edge<>("functions", "loops"));

    @Test
    void refusesAnEdgeThatWouldCloseACycle() {
        assertThat(Dag.wouldCreateCycle(edges, "variables", "functions")).isTrue();
        assertThat(Dag.wouldCreateCycle(edges, "variables", "variables")).isTrue();
        assertThat(Dag.wouldCreateCycle(edges, "functions", "variables")).isFalse();
    }

    @Test
    void ordersPrerequisitesFirstWithStableTieBreak() {
        var order = Dag.topologicalOrder(List.of("functions", "zeta", "loops", "variables", "alpha"), edges,
                Comparator.naturalOrder());
        assertThat(order.indexOf("variables")).isLessThan(order.indexOf("loops"));
        assertThat(order.indexOf("loops")).isLessThan(order.indexOf("functions"));
        assertThat(order.get(0)).isEqualTo("alpha");
    }

    @Test
    void reportsACycle() {
        var cyclic = List.of(new Edge<>("a", "b"), new Edge<>("b", "a"));
        assertThat(Dag.findCycle(List.of("a", "b"), cyclic)).isPresent();
        assertThat(Dag.findCycle(List.of("loops", "variables", "functions"), edges)).isEmpty();
        assertThatThrownBy(() -> Dag.topologicalOrder(List.of("a", "b"), cyclic, Comparator.naturalOrder()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
