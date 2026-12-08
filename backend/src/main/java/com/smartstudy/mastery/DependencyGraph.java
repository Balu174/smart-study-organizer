package com.smartstudy.mastery;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Prerequisite graph for one scope (M.14). Edges point from a concept to its prerequisites.
 * Cycle detection uses DFS with colour marking, ordering uses Kahn's algorithm with a {@link Deque}.
 */
public final class DependencyGraph {

    private final Map<UUID, Set<UUID>> prereqs = new LinkedHashMap<>();   // concept → prerequisites
    private final Map<UUID, Set<UUID>> dependants = new HashMap<>();      // prerequisite → concepts that need it

    public DependencyGraph(Collection<UUID> nodes) {
        nodes.forEach(this::node);
    }

    private void node(UUID id) {
        prereqs.computeIfAbsent(id, k -> new LinkedHashSet<>());
        dependants.computeIfAbsent(id, k -> new LinkedHashSet<>());
    }

    /** Adds an edge "concept needs prerequisite". Returns false (and changes nothing) if it would create a cycle. */
    public boolean addEdge(UUID concept, UUID prerequisite) {
        if (concept.equals(prerequisite) || wouldCreateCycle(concept, prerequisite)) {
            return false;
        }
        node(concept);
        node(prerequisite);
        prereqs.get(concept).add(prerequisite);
        dependants.get(prerequisite).add(concept);
        return true;
    }

    /** True if the prerequisite already (transitively) depends on the concept. */
    public boolean wouldCreateCycle(UUID concept, UUID prerequisite) {
        return concept.equals(prerequisite) || ancestors(prerequisite).contains(concept);
    }

    /** DFS with white/grey/black colouring: true if the graph has a cycle. */
    public boolean hasCycle() {
        Map<UUID, Integer> colour = new HashMap<>();   // absent = white, 1 = grey, 2 = black
        for (UUID start : prereqs.keySet()) {
            if (colour.containsKey(start)) {
                continue;
            }
            Deque<Iterator> stack = new ArrayDeque<>();
            colour.put(start, 1);
            stack.push(new Iterator(start, new ArrayList<>(prereqs.get(start))));
            while (!stack.isEmpty()) {
                Iterator top = stack.peek();
                if (top.index < top.next.size()) {
                    UUID n = top.next.get(top.index++);
                    Integer c = colour.get(n);
                    if (c == null) {
                        colour.put(n, 1);
                        stack.push(new Iterator(n, new ArrayList<>(prereqs.getOrDefault(n, Set.of()))));
                    } else if (c == 1) {
                        return true;
                    }
                } else {
                    colour.put(top.node, 2);
                    stack.pop();
                }
            }
        }
        return false;
    }

    private static final class Iterator {
        final UUID node;
        final List<UUID> next;
        int index;

        Iterator(UUID node, List<UUID> next) {
            this.node = node;
            this.next = next;
        }
    }

    /** Kahn's algorithm: prerequisites first; ties keep insertion order. Throws if there is a cycle. */
    public List<UUID> topologicalOrder() {
        Map<UUID, Integer> inDegree = new LinkedHashMap<>();
        prereqs.forEach((c, ps) -> inDegree.put(c, ps.size()));
        Deque<UUID> ready = new ArrayDeque<>();
        inDegree.forEach((c, d) -> {
            if (d == 0) {
                ready.add(c);
            }
        });
        List<UUID> order = new ArrayList<>();
        while (!ready.isEmpty()) {
            UUID n = ready.poll();
            order.add(n);
            for (UUID d : dependants.getOrDefault(n, Set.of())) {
                if (inDegree.merge(d, -1, Integer::sum) == 0) {
                    ready.add(d);
                }
            }
        }
        if (order.size() != prereqs.size()) {
            throw new IllegalStateException("The prerequisite graph has a cycle");
        }
        return order;
    }

    /** Everything the concept builds on, nearest first (BFS). */
    public Set<UUID> ancestors(UUID concept) {
        return bfs(concept, prereqs);
    }

    /** Everything that builds on the concept, nearest first (BFS). */
    public Set<UUID> descendants(UUID concept) {
        return bfs(concept, dependants);
    }

    private static Set<UUID> bfs(UUID start, Map<UUID, Set<UUID>> edges) {
        Set<UUID> seen = new LinkedHashSet<>();
        Deque<UUID> queue = new ArrayDeque<>(edges.getOrDefault(start, Set.of()));
        while (!queue.isEmpty()) {
            UUID n = queue.poll();
            if (seen.add(n)) {
                queue.addAll(edges.getOrDefault(n, Set.of()));
            }
        }
        seen.remove(start);
        return seen;
    }

    /** Concepts not yet understood whose prerequisites are all understood or mastered: the next things to learn. */
    public List<UUID> frontier(Map<UUID, MasteryState> states) {
        List<UUID> out = new ArrayList<>();
        prereqs.forEach((c, ps) -> {
            if (!MasteryState.STRONG.contains(states.getOrDefault(c, MasteryState.NOT_STARTED))
                    && ps.stream().allMatch(p -> MasteryState.STRONG.contains(states.getOrDefault(p, MasteryState.NOT_STARTED)))) {
                out.add(c);
            }
        });
        return out;
    }

    public Set<UUID> prerequisitesOf(UUID concept) {
        return prereqs.getOrDefault(concept, Set.of());
    }
}
