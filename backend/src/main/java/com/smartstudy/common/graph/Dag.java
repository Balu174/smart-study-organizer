package com.smartstudy.common.graph;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Small directed-graph helpers for prerequisite graphs. An edge {@code (a, b)} means "a needs b first"
 * (b is a prerequisite of a). Used to reject cycles and to order concepts so prerequisites come first.
 */
public final class Dag {
    private Dag() {}

    /** One "needs" edge: {@code concept} needs {@code prerequisite} first. */
    public record Edge<T>(T concept, T prerequisite) {}

    /** True if adding "concept needs prerequisite" would close a loop (including a self-loop). */
    public static <T> boolean wouldCreateCycle(Collection<Edge<T>> edges, T concept, T prerequisite) {
        if (concept.equals(prerequisite)) {
            return true;
        }
        // A cycle appears if "prerequisite" already (transitively) needs "concept".
        Map<T, List<T>> needs = adjacency(edges);
        Deque<T> stack = new ArrayDeque<>(List.of(prerequisite));
        Set<T> seen = new HashSet<>();
        while (!stack.isEmpty()) {
            T current = stack.pop();
            if (current.equals(concept)) {
                return true;
            }
            if (seen.add(current)) {
                stack.addAll(needs.getOrDefault(current, List.of()));
            }
        }
        return false;
    }

    /** Returns one cycle (as a list of nodes) if the graph has any. */
    public static <T> Optional<List<T>> findCycle(Collection<T> nodes, Collection<Edge<T>> edges) {
        Map<T, List<T>> needs = adjacency(edges);
        Map<T, Integer> colour = new HashMap<>(); // 0 = new, 1 = on stack, 2 = done
        for (T start : nodes) {
            if (colour.getOrDefault(start, 0) != 0) {
                continue;
            }
            Deque<T> path = new ArrayDeque<>();
            Optional<List<T>> cycle = dfs(start, needs, colour, path);
            if (cycle.isPresent()) {
                return cycle;
            }
        }
        return Optional.empty();
    }

    private static <T> Optional<List<T>> dfs(T node, Map<T, List<T>> needs, Map<T, Integer> colour, Deque<T> path) {
        colour.put(node, 1);
        path.addLast(node);
        for (T next : needs.getOrDefault(node, List.of())) {
            int c = colour.getOrDefault(next, 0);
            if (c == 1) {
                List<T> cycle = new ArrayList<>();
                boolean in = false;
                for (T p : path) {
                    if (p.equals(next)) {
                        in = true;
                    }
                    if (in) {
                        cycle.add(p);
                    }
                }
                cycle.add(next);
                return Optional.of(cycle);
            }
            if (c == 0) {
                Optional<List<T>> found = dfs(next, needs, colour, path);
                if (found.isPresent()) {
                    return found;
                }
            }
        }
        path.removeLast();
        colour.put(node, 2);
        return Optional.empty();
    }

    /**
     * Orders nodes so every prerequisite comes before the concepts that need it (Kahn's algorithm).
     * Among nodes that are ready at the same time, {@code tieBreak} decides (e.g. priority, then order index).
     * Edges to nodes outside {@code nodes} are ignored.
     *
     * @throws IllegalArgumentException if the graph has a cycle
     */
    public static <T> List<T> topologicalOrder(Collection<T> nodes, Collection<Edge<T>> edges, Comparator<T> tieBreak) {
        Set<T> nodeSet = new LinkedHashSet<>(nodes);
        Map<T, Integer> missing = new HashMap<>();
        Map<T, List<T>> unlocks = new HashMap<>();
        nodeSet.forEach(n -> missing.put(n, 0));
        for (Edge<T> e : edges) {
            if (nodeSet.contains(e.concept()) && nodeSet.contains(e.prerequisite()) && !e.concept().equals(e.prerequisite())) {
                missing.merge(e.concept(), 1, Integer::sum);
                unlocks.computeIfAbsent(e.prerequisite(), k -> new ArrayList<>()).add(e.concept());
            }
        }
        PriorityQueue<T> ready = new PriorityQueue<>(tieBreak);
        missing.forEach((n, count) -> {
            if (count == 0) {
                ready.add(n);
            }
        });
        List<T> order = new ArrayList<>(nodeSet.size());
        while (!ready.isEmpty()) {
            T n = ready.poll();
            order.add(n);
            for (T next : unlocks.getOrDefault(n, List.of())) {
                if (missing.merge(next, -1, Integer::sum) == 0) {
                    ready.add(next);
                }
            }
        }
        if (order.size() != nodeSet.size()) {
            throw new IllegalArgumentException("The prerequisite graph contains a cycle.");
        }
        return order;
    }

    private static <T> Map<T, List<T>> adjacency(Collection<Edge<T>> edges) {
        Map<T, List<T>> needs = new HashMap<>();
        for (Edge<T> e : edges) {
            needs.computeIfAbsent(e.concept(), k -> new ArrayList<>()).add(e.prerequisite());
        }
        return needs;
    }
}
