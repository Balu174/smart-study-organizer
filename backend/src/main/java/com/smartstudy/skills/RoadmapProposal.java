package com.smartstudy.skills;

import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.graph.Dag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A roadmap the AI proposed for a custom goal. It is only a proposal: Java checks it (size, duplicates, unknown
 * prerequisites, loops) and the student reviews and edits it before anything is saved.
 */
public record RoadmapProposal(@Valid @Size(max = 40) List<Item> concepts, @Valid @Size(max = 5) List<ProjectIdea> projects) {

    public static final int MIN = 3;
    public static final int MAX = 25;

    public record Item(@NotBlank @Size(max = 200) String title, @Size(max = 2000) String summary, String kind,
                       @Min(5) @Max(600) Integer estimatedMinutes, @Size(max = 30) List<String> prerequisites) {}

    public record ProjectIdea(@NotBlank @Size(max = 200) String title, @Size(max = 1000) String description,
                              @Size(max = 25) List<String> conceptTitles) {}

    private static final Set<String> KINDS = Set.of("PROCEDURAL", "CONCEPTUAL", "THEORY");

    /**
     * Cleans and checks a proposal. {@code strict=false} (the model's raw answer) repairs problems: duplicates are dropped,
     * unknown or looping prerequisites are removed. {@code strict=true} (the student's edited version) rejects them.
     */
    public static RoadmapProposal validate(RoadmapProposal in, boolean strict) {
        if (in == null || in.concepts() == null || in.concepts().isEmpty()) {
            throw new ValidationException("The roadmap has no topics.");
        }
        Map<String, Item> byKey = new LinkedHashMap<>();
        for (Item i : in.concepts()) {
            String key = key(i.title());
            if (key.isEmpty()) {
                continue;
            }
            if (byKey.containsKey(key)) {
                if (strict) {
                    throw ValidationException.forField("concepts", "Two topics are called \"" + i.title().trim() + "\". Rename or remove one.");
                }
                continue;
            }
            if (byKey.size() == MAX) {
                if (strict) {
                    throw ValidationException.forField("concepts", "A roadmap can hold up to " + MAX + " topics.");
                }
                break;
            }
            byKey.put(key, i);
        }
        if (byKey.size() < MIN) {
            throw ValidationException.forField("concepts", "A roadmap needs at least " + MIN + " topics.");
        }
        List<Dag.Edge<String>> edges = new ArrayList<>();
        Map<String, List<String>> cleanPre = new HashMap<>();
        for (Map.Entry<String, Item> e : byKey.entrySet()) {
            List<String> kept = new ArrayList<>();
            for (String p : e.getValue().prerequisites() == null ? List.<String>of() : e.getValue().prerequisites()) {
                String pk = key(p);
                if (!byKey.containsKey(pk) || pk.equals(e.getKey()) || kept.contains(pk)) {
                    if (strict && !pk.equals(e.getKey()) && !byKey.containsKey(pk)) {
                        throw ValidationException.forField("concepts", "\"" + e.getValue().title().trim() + "\" needs \"" + p + "\", which is not in the list.");
                    }
                    if (strict && pk.equals(e.getKey())) {
                        throw ValidationException.forField("concepts", "A topic cannot be its own prerequisite.");
                    }
                    continue;
                }
                if (Dag.wouldCreateCycle(edges, e.getKey(), pk)) {
                    if (strict) {
                        throw ValidationException.forField("concepts", "\"" + e.getValue().title().trim() + "\" and \"" + p + "\" depend on each other. Remove one link.");
                    }
                    continue;
                }
                edges.add(new Dag.Edge<>(e.getKey(), pk));
                kept.add(pk);
            }
            cleanPre.put(e.getKey(), kept);
        }
        List<String> order = Dag.topologicalOrder(byKey.keySet(), edges, Comparator.comparingInt(new ArrayList<>(byKey.keySet())::indexOf));
        List<Item> out = new ArrayList<>();
        for (String k : order) {
            Item i = byKey.get(k);
            String kind = i.kind() != null && KINDS.contains(i.kind().toUpperCase(Locale.ROOT)) ? i.kind().toUpperCase(Locale.ROOT) : "CONCEPTUAL";
            int minutes = i.estimatedMinutes() == null ? 45 : Math.max(5, Math.min(600, i.estimatedMinutes()));
            List<String> pre = cleanPre.get(k).stream().map(p -> byKey.get(p).title().trim()).toList();
            out.add(new Item(i.title().trim(), i.summary() == null ? null : i.summary().trim(), kind, minutes, pre));
        }
        List<ProjectIdea> projects = new ArrayList<>();
        for (ProjectIdea p : in.projects() == null ? List.<ProjectIdea>of() : in.projects()) {
            if (projects.size() < 3 && p != null && p.title() != null && !p.title().isBlank()) {
                projects.add(new ProjectIdea(p.title().trim(), p.description(), p.conceptTitles() == null ? List.of() : p.conceptTitles()));
            }
        }
        return new RoadmapProposal(out, projects);
    }

    private static String key(String title) {
        return title == null ? "" : title.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
