package com.smartstudy.planner;

import com.smartstudy.common.graph.Dag;
import com.smartstudy.planner.PlanModels.PlanConcept;
import com.smartstudy.planner.PlanModels.PlanInput;
import com.smartstudy.planner.PlanModels.PlanResult;
import com.smartstudy.planner.PlanModels.PlanSummary;
import com.smartstudy.planner.PlanModels.PlannedItem;
import com.smartstudy.planner.PlanModels.TriageOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Deterministic exam-preparation planner (M.5). Same input → same plan.
 *
 * <ol>
 *   <li>Effort per topic from its state (100% … 10% of its estimated minutes) and the mode.</li>
 *   <li>Order: prerequisites first (topological sort), then priority = weight × (1 − readiness).</li>
 *   <li>The last study day(s) are reserved for revision; one mock exam when at least 4 days remain.</li>
 *   <li>Days are filled with 25–50 minute sessions, keeping 15% slack.</li>
 *   <li>If time is short, the lowest-priority topics are set aside (DEPRIORITISED) and listed — never dropped silently.</li>
 * </ol>
 */
@Component
public class ExamPlanner extends AbstractPlanner<PlanInput> {

    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private static final Map<String, Double> STATE_EFFORT = Map.of(
            "NOT_STARTED", 1.0, "UPCOMING", 1.0, "CURRENTLY_LEARNING", 0.7, "NEEDS_PRACTICE", 0.5,
            "NEEDS_REVISION", 0.35, "DEMONSTRATED_UNDERSTANDING", 0.2, "MASTERED", 0.1);
    private static final Set<String> PROCEDURAL = Set.of("PROGRAMMING", "MATHEMATICS", "PHYSICS", "CHEMISTRY", "ACCOUNTING", "ECONOMICS");

    /** Suggested mode from days left: ≤ 5 → Sprint; > 21 → Deep learning; otherwise Exam preparation. */
    public static String suggestMode(long daysLeft, int sprintThresholdDays) {
        if (daysLeft <= sprintThresholdDays) {
            return PlanModels.SPRINT;
        }
        return daysLeft > 21 ? PlanModels.DEEP : PlanModels.PREP;
    }

    @Override
    protected List<LocalDate> days(PlanInput in) {
        List<LocalDate> days = new ArrayList<>();
        for (LocalDate d = in.today(); d.isBefore(in.examDate()); d = d.plusDays(1)) {
            days.add(d);
        }
        return days;
    }

    @Override
    protected PlanResult compose(PlanInput in, List<LocalDate> days) {
        List<String> notes = new ArrayList<>();
        long daysLeft = ChronoUnit.DAYS.between(in.today(), in.examDate());
        Map<LocalDate, Integer> remaining = new LinkedHashMap<>();
        days.forEach(d -> remaining.put(d, capacity(in, d)));
        List<LocalDate> studyDays = days.stream().filter(d -> remaining.get(d) >= MIN_SESSION).toList();

        int revisionCount = studyDays.size() >= 8 ? 2 : studyDays.size() >= 2 ? 1 : 0;
        List<LocalDate> revisionDays = studyDays.subList(studyDays.size() - revisionCount, studyDays.size());
        List<LocalDate> learningDays = studyDays.subList(0, studyDays.size() - revisionCount);
        if (revisionCount == 0 && !studyDays.isEmpty()) {
            notes.add("Only one study day is left, so there is no separate revision day.");
            learningDays = studyDays;
        }

        List<PlannedItem> items = new ArrayList<>();
        // Mock exam on the last learning day (pattern-based; questions will be labelled by origin).
        if (daysLeft >= 4 && !learningDays.isEmpty()) {
            LocalDate mockDay = learningDays.get(learningDays.size() - 1);
            int duration = in.examDurationMinutes() == null ? 90 : in.examDurationMinutes();
            int mock = Math.min(Math.min(180, duration), remaining.get(mockDay));
            // A useful mock needs the full paper, or at least 45 minutes of it.
            if (mock >= Math.min(duration, 45)) {
                items.add(new PlannedItem(null, "MOCK_EXAM", "Mock exam in the exam pattern", mockDay, mock, 0, "MUST", "PENDING",
                        false, "Practise under exam conditions. Questions are labelled by where they come from."));
                remaining.merge(mockDay, -mock, Integer::sum);
            } else {
                notes.add("There wasn't room for a mock exam; add time on " + DAY.format(mockDay) + " if you'd like one.");
            }
        }

        Map<UUID, PlanConcept> byId = new LinkedHashMap<>();
        in.concepts().forEach(c -> byId.put(c.id(), c));
        double medianWeight = median(in.concepts().stream().map(PlanConcept::weight).toList());
        // No session may be longer than the longest study day, or it could never be placed.
        int longestDay = learningDays.stream().mapToInt(remaining::get).max().orElse(MAX_SESSION);
        Map<UUID, List<PlannedItem>> work = new LinkedHashMap<>();
        for (PlanConcept c : in.concepts()) {
            work.put(c.id(), sessionsFor(in, c, medianWeight, longestDay));
        }

        List<UUID> order = order(in.concepts(), byId);
        int learningCapacity = learningDays.stream().mapToInt(remaining::get).sum();
        int required = work.values().stream().flatMap(List::stream).mapToInt(PlannedItem::minutes).sum();

        // Triage: keep the most important topics (with the prerequisites they need) while they fit.
        Set<UUID> kept = new LinkedHashSet<>(order);
        if (required > learningCapacity) {
            kept = triage(in.concepts(), byId, work, learningCapacity);
        }
        Set<UUID> must = mustSet(in.concepts(), kept);

        // Fill learning days in order: prerequisites first, then priority.
        List<PlannedItem> setAside = new ArrayList<>();
        int dayIndex = 0;
        for (UUID id : order) {
            for (PlannedItem s : work.get(id)) {
                String priority = must.contains(id) ? "MUST" : "SHOULD";
                if (!kept.contains(id)) {
                    setAside.add(aside(s, "Not enough time before the exam: lower weight and you're further along."));
                    continue;
                }
                while (dayIndex < learningDays.size() && remaining.get(learningDays.get(dayIndex)) < s.minutes()) {
                    dayIndex++;
                }
                if (dayIndex >= learningDays.size()) {
                    setAside.add(aside(s, "Didn't fit into your study time before the exam."));
                    continue;
                }
                LocalDate day = learningDays.get(dayIndex);
                remaining.merge(day, -s.minutes(), Integer::sum);
                items.add(new PlannedItem(s.conceptId(), s.activityType(), s.title(), day, s.minutes(), 0, priority, "PENDING",
                        s.foundation(), s.reason()));
            }
        }

        // Revision days: rotate through the units of the topics that are planned.
        Map<String, List<UUID>> units = new LinkedHashMap<>();
        order.stream().filter(kept::contains).map(byId::get)
                .sorted(Comparator.comparingInt(PlanConcept::unitNumber))
                .forEach(c -> units.computeIfAbsent("Unit " + c.unitNumber() + ": " + c.unitTitle(), k -> new ArrayList<>()).add(c.id()));
        List<String> unitNames = new ArrayList<>(units.keySet());
        int next = 0;
        for (LocalDate day : revisionDays) {
            int cap = remaining.get(day);
            int count = Math.max(1, Math.min(unitNames.size(), cap / MIN_SESSION));
            int each = Math.max(MIN_SESSION, Math.min(MAX_SESSION, unitNames.isEmpty() ? cap : cap / count));
            while (!unitNames.isEmpty() && cap >= each) {
                String unit = unitNames.get(next % unitNames.size());
                items.add(new PlannedItem(null, "REVISION", "Revise " + unit, day, each, 0, "MUST", "PENDING", false,
                        "Revision day before the exam."));
                cap -= each;
                next++;
                if (next % unitNames.size() == 0 && cap < each) {
                    break;
                }
            }
            remaining.put(day, cap);
        }

        // Summary, notes and options.
        List<String> asideTitles = setAside.stream().map(PlannedItem::title).distinct().toList();
        List<TriageOption> options = new ArrayList<>();
        int asideMinutes = setAside.stream().mapToInt(PlannedItem::minutes).sum();
        if (!setAside.isEmpty()) {
            int perDay = Math.max(5, (int) Math.ceil(asideMinutes / (double) Math.max(1, learningDays.size()) / (1 - SLACK)));
            options.add(new TriageOption("ADD_MINUTES", "Add " + perDay + " min/day", perDay));
            if (!PlanModels.SPRINT.equals(in.mode())) {
                options.add(new TriageOption("SWITCH_TO_SPRINT", "Switch to Exam Sprint", null));
            }
            options.add(new TriageOption("KEEP", "Keep as is", null));
            notes.add("There isn't enough time for everything, so " + asideTitles.size()
                    + " sessions are set aside (not deleted). They are listed below with the reason.");
        }
        if (in.weightsAssumed()) {
            notes.add("Assumed equal weighting: there are no past-paper questions linked to units yet.");
        }
        if (in.portionsAssumed()) {
            notes.add("No portions are set for this exam, so the whole subject is planned.");
        }
        notes.add("15% of your study time is kept free as a buffer.");

        List<PlannedItem> all = new ArrayList<>(items);
        all.sort(Comparator.comparing(PlannedItem::date).thenComparing(i -> "REVISION".equals(i.activityType()) ? 1 : 0)
                .thenComparing(i -> "MOCK_EXAM".equals(i.activityType()) ? 1 : 0));
        all.addAll(setAside);
        List<PlannedItem> numbered = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            numbered.add(all.get(i).withOrder(i));
        }
        int available = studyDays.stream().mapToInt(d -> capacity(in, d)).sum();
        return new PlanResult(numbered, new PlanSummary(notes, required, available, asideTitles, options, revisionDays,
                suggestMode(daysLeft, 5)));
    }

    /** Sessions for one topic, from its state and the mode. */
    List<PlannedItem> sessionsFor(PlanInput in, PlanConcept c, double medianWeight, int maxSession) {
        double factor = STATE_EFFORT.getOrDefault(c.state(), 1.0);
        double mode = switch (in.mode()) {
            case PlanModels.DEEP -> 1.25;
            case PlanModels.SPRINT -> c.weight() < medianWeight ? 0.6 : 1.0;
            default -> 1.0;
        };
        int effort = (int) Math.round(c.estimatedMinutes() * factor * mode) - c.doneMinutes();
        if (effort < 10) {
            return List.of();
        }
        String practice = PROCEDURAL.contains(in.subjectCategory()) ? "PROBLEM_SOLVING" : "WRITTEN_PRACTICE";
        String reason = "Unit " + c.unitNumber() + " · " + reason(in, c);
        List<PlannedItem> out = new ArrayList<>();
        switch (c.state()) {
            case "NOT_STARTED", "UPCOMING", "CURRENTLY_LEARNING" -> {
                double learnShare = PlanModels.SPRINT.equals(in.mode()) ? 0.4 : 0.6;
                int learn = (int) Math.round(effort * learnShare);
                sessions(learn, maxSession).forEach(m -> out.add(item(c, "CONCEPT_LEARNING", c.title() + " — learn", m, reason)));
                sessions(effort - learn, maxSession).forEach(m -> out.add(item(c, practice, c.title() + " — practice", m, reason)));
            }
            case "NEEDS_PRACTICE" -> sessions(effort, maxSession).forEach(m -> out.add(item(c, practice, c.title() + " — practice", m, reason)));
            case "DEMONSTRATED_UNDERSTANDING" ->
                    sessions(effort, maxSession).forEach(m -> out.add(item(c, "ASSESSMENT", c.title() + " — exam-style practice", m, reason)));
            default -> sessions(effort, maxSession).forEach(m -> out.add(item(c, "REVISION", c.title() + " — revise", m, reason)));
        }
        return out;
    }

    private static PlannedItem item(PlanConcept c, String type, String title, int minutes, String reason) {
        return new PlannedItem(c.id(), type, title, null, minutes, 0, "SHOULD", "PENDING", c.foundation(), reason);
    }

    private static PlannedItem aside(PlannedItem s, String reason) {
        return new PlannedItem(s.conceptId(), s.activityType(), s.title(), null, s.minutes(), 0, "OPTIONAL", "DEPRIORITISED",
                s.foundation(), reason);
    }

    private static String reason(PlanInput in, PlanConcept c) {
        if (c.foundation()) {
            return "Foundation: needed before " + c.foundationFor();
        }
        String state = switch (c.state()) {
            case "NOT_STARTED", "UPCOMING" -> "New topic";
            case "CURRENTLY_LEARNING" -> "You've started this";
            case "NEEDS_PRACTICE" -> "Needs more practice";
            case "NEEDS_REVISION" -> "Due for revision";
            case "DEMONSTRATED_UNDERSTANDING" -> "Exam-style practice to keep it sharp";
            default -> "Quick revision";
        };
        double avg = in.concepts().stream().mapToDouble(PlanConcept::weight).average().orElse(1);
        return !in.weightsAssumed() && c.weight() > avg ? state + "; appears often in your past papers" : state;
    }

    /** Prerequisites first; among ready topics the higher weight × (1 − readiness) goes first. */
    static List<UUID> order(List<PlanConcept> concepts, Map<UUID, PlanConcept> byId) {
        List<Dag.Edge<UUID>> edges = new ArrayList<>();
        for (PlanConcept c : concepts) {
            for (UUID p : c.prerequisites()) {
                if (byId.containsKey(p)) {
                    edges.add(new Dag.Edge<>(c.id(), p));
                }
            }
        }
        Comparator<UUID> tie = Comparator.<UUID>comparingDouble(id -> -priority(byId.get(id)))
                .thenComparingInt(id -> byId.get(id).unitNumber())
                .thenComparingInt(id -> byId.get(id).orderIndex())
                .thenComparing(id -> byId.get(id).title());
        return Dag.topologicalOrder(byId.keySet(), edges, tie);
    }

    static double priority(PlanConcept c) {
        return c.weight() * (1 - c.readiness());
    }

    /** Greedy by priority; a topic is kept only together with the (planned) prerequisites it needs. */
    private static Set<UUID> triage(List<PlanConcept> concepts, Map<UUID, PlanConcept> byId, Map<UUID, List<PlannedItem>> work,
                                    int capacity) {
        List<PlanConcept> ranked = concepts.stream().filter(c -> !c.foundation())
                .sorted(Comparator.comparingDouble((PlanConcept c) -> -priority(c)).thenComparingInt(PlanConcept::unitNumber)
                        .thenComparingInt(PlanConcept::orderIndex))
                .toList();
        Set<UUID> kept = new LinkedHashSet<>();
        int used = 0;
        for (PlanConcept c : ranked) {
            Set<UUID> needed = closure(c.id(), byId);
            needed.removeAll(kept);
            int cost = needed.stream().mapToInt(id -> minutes(work.get(id))).sum();
            if (used + cost <= capacity) {
                kept.addAll(needed);
                used += cost;
            }
        }
        return kept;
    }

    private static Set<UUID> closure(UUID id, Map<UUID, PlanConcept> byId) {
        Set<UUID> out = new HashSet<>();
        List<UUID> stack = new ArrayList<>(List.of(id));
        while (!stack.isEmpty()) {
            UUID cur = stack.remove(stack.size() - 1);
            if (byId.containsKey(cur) && out.add(cur)) {
                stack.addAll(byId.get(cur).prerequisites());
            }
        }
        return out;
    }

    /** The top half of the kept topics by priority, plus the foundations they need, are MUST; the rest SHOULD. */
    private static Set<UUID> mustSet(List<PlanConcept> concepts, Set<UUID> kept) {
        Map<UUID, PlanConcept> byId = concepts.stream().collect(Collectors.toMap(PlanConcept::id, c -> c, (a, b) -> a, HashMap::new));
        List<PlanConcept> keptRanked = concepts.stream().filter(c -> kept.contains(c.id()) && !c.foundation())
                .sorted(Comparator.comparingDouble(c -> -priority(c))).toList();
        Set<UUID> must = new HashSet<>();
        keptRanked.subList(0, (keptRanked.size() + 1) / 2).forEach(c -> must.addAll(closure(c.id(), byId)));
        must.retainAll(kept);
        return must;
    }

    private static int minutes(List<PlannedItem> items) {
        return items == null ? 0 : items.stream().mapToInt(PlannedItem::minutes).sum();
    }

    private static double median(List<Double> values) {
        if (values.isEmpty()) {
            return 0;
        }
        List<Double> s = values.stream().sorted().toList();
        int n = s.size();
        return n % 2 == 1 ? s.get(n / 2) : (s.get(n / 2 - 1) + s.get(n / 2)) / 2;
    }
}
