package com.smartstudy.planner;

import com.smartstudy.common.graph.Dag;
import com.smartstudy.planner.PlanModels.PlanConcept;
import com.smartstudy.planner.PlanModels.PlanResult;
import com.smartstudy.planner.PlanModels.PlanSummary;
import com.smartstudy.planner.PlanModels.PlannedItem;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Weekly roadmap for a skill goal: topics in prerequisite order spread over weeks using the goal's weekly minutes
 * (15% slack), project milestones placed right after the topics they use, and a projected completion date.
 */
@Component
public class SkillPlanner extends AbstractPlanner<SkillPlanner.SkillInput> {

    public static final int MAX_WEEKS = 260;
    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    public record MilestoneSlot(UUID milestoneId, String title, int minutes, Set<UUID> conceptIds) {}

    public record SkillInput(LocalDate today, int weeklyMinutes, LocalDate targetDate, List<PlanConcept> concepts,
                             List<MilestoneSlot> milestones) {}

    /** Result plus the projected finish, so the goal can show it with its reason. */
    public record Projection(LocalDate completionDate, String reason) {}

    @Override
    protected List<LocalDate> days(SkillInput in) {
        List<LocalDate> weeks = new ArrayList<>();
        for (int w = 0; w < MAX_WEEKS; w++) {
            weeks.add(in.today().plusWeeks(w));
        }
        return weeks;
    }

    public static int weeklyCapacity(int weeklyMinutes) {
        return Math.max(MIN_SESSION, (int) Math.floor(weeklyMinutes * (1 - SLACK)));
    }

    @Override
    protected PlanResult compose(SkillInput in, List<LocalDate> weeks) {
        int capacity = weeklyCapacity(in.weeklyMinutes());
        Map<UUID, PlanConcept> byId = new LinkedHashMap<>();
        in.concepts().forEach(c -> byId.put(c.id(), c));
        List<Dag.Edge<UUID>> edges = new ArrayList<>();
        in.concepts().forEach(c -> c.prerequisites().stream().filter(byId::containsKey).forEach(p -> edges.add(new Dag.Edge<>(c.id(), p))));
        List<UUID> order = Dag.topologicalOrder(byId.keySet(), edges,
                Comparator.<UUID>comparingInt(id -> byId.get(id).orderIndex()).thenComparing(id -> byId.get(id).title()));

        List<PlannedItem> items = new ArrayList<>();
        int[] week = {0};
        int[] left = {capacity};
        Set<UUID> placed = new HashSet<>();
        List<MilestoneSlot> waiting = new ArrayList<>(in.milestones());
        for (UUID id : order) {
            PlanConcept c = byId.get(id);
            for (PlannedItem s : sessionsFor(c, capacity)) {
                items.add(place(s, weeks, week, left, capacity));
            }
            placed.add(id);
            placeReadyMilestones(waiting, placed, items, weeks, week, left, capacity, false);
        }
        placeReadyMilestones(waiting, placed, items, weeks, week, left, capacity, true);

        List<PlannedItem> numbered = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            numbered.add(items.get(i).withOrder(i));
        }
        int required = items.stream().mapToInt(PlannedItem::minutes).sum();
        Projection p = projection(in, items);
        List<String> notes = new ArrayList<>();
        notes.add(p.reason());
        notes.add("15% of your weekly time is kept free as a buffer.");
        if (in.weeklyMinutes() < 30) {
            notes.add("With less than 30 minutes a week, each week holds one short session.");
        }
        return new PlanResult(numbered, new PlanSummary(notes, required, capacity, List.of(), List.of(), List.of(), PlanModels.SKILL));
    }

    public static Projection projection(SkillInput in, List<PlannedItem> items) {
        if (items.isEmpty()) {
            return new Projection(in.today(), "Nothing is left to schedule in this roadmap.");
        }
        LocalDate last = items.stream().map(PlannedItem::date).max(Comparator.naturalOrder()).orElse(in.today());
        LocalDate finish = last.plusDays(6);
        long weeks = Math.max(1, ChronoUnit.WEEKS.between(in.today(), last) + 1);
        String reason = "At " + in.weeklyMinutes() + " minutes a week this takes about " + weeks + (weeks == 1 ? " week" : " weeks")
                + ", so you'd finish around " + DATE_FORMAT.format(finish) + ".";
        if (in.targetDate() != null && finish.isAfter(in.targetDate())) {
            int total = items.stream().mapToInt(PlannedItem::minutes).sum();
            long weeksToTarget = Math.max(1, ChronoUnit.WEEKS.between(in.today(), in.targetDate()));
            long needed = (long) Math.ceil(total / (double) weeksToTarget / (1 - SLACK));
            reason += " To finish by " + DATE_FORMAT.format(in.targetDate()) + ", you'd need about " + needed + " minutes a week.";
        }
        return new Projection(finish, reason);
    }

    private static List<PlannedItem> sessionsFor(PlanConcept c, int capacity) {
        double factor = switch (c.state()) {
            case "CURRENTLY_LEARNING" -> 0.7;
            case "NEEDS_PRACTICE" -> 0.5;
            case "NEEDS_REVISION" -> 0.35;
            case "DEMONSTRATED_UNDERSTANDING" -> 0.2;
            case "MASTERED" -> 0.1;
            default -> 1.0;
        };
        int effort = (int) Math.round(c.estimatedMinutes() * factor) - c.doneMinutes();
        List<PlannedItem> out = new ArrayList<>();
        if (effort < 10) {
            return out;
        }
        boolean learning = Set.of("NOT_STARTED", "UPCOMING", "CURRENTLY_LEARNING").contains(c.state());
        int learn = learning ? (int) Math.round(effort * 0.6) : 0;
        if (learn > 0 && effort - learn < MIN_SESSION) {
            learn = effort;   // too little practice for its own session: keep it with the learning time
        }
        String why = "Next step in your roadmap";
        sessions(learn, capacity).forEach(m -> out.add(new PlannedItem(c.id(), "CONCEPT_LEARNING", c.title() + " — learn", null, m, 0,
                "SHOULD", "PENDING", false, why)));
        sessions(effort - learn, capacity).forEach(m -> out.add(new PlannedItem(c.id(), "PRACTICE", c.title() + " — practice", null, m, 0,
                "SHOULD", "PENDING", false, why)));
        return out;
    }

    private static void placeReadyMilestones(List<MilestoneSlot> waiting, Set<UUID> placed, List<PlannedItem> items,
                                             List<LocalDate> weeks, int[] week, int[] left, int capacity, boolean all) {
        var it = waiting.iterator();
        while (it.hasNext()) {
            MilestoneSlot m = it.next();
            if (all || (!m.conceptIds().isEmpty() && placed.containsAll(m.conceptIds()))) {
                for (int minutes : sessions(m.minutes(), capacity)) {
                    items.add(place(new PlannedItem(null, "PROJECT_WORK", "Project: " + m.title(), null, minutes, 0, "SHOULD",
                            "PENDING", false, "Apply what you just learned", m.milestoneId()), weeks, week, left, capacity));
                }
                it.remove();
            }
        }
    }

    private static PlannedItem place(PlannedItem s, List<LocalDate> weeks, int[] week, int[] left, int capacity) {
        if (left[0] < s.minutes() && left[0] < capacity) {
            week[0] = Math.min(week[0] + 1, weeks.size() - 1);
            left[0] = capacity;
        }
        left[0] -= s.minutes();
        return new PlannedItem(s.conceptId(), s.activityType(), s.title(), weeks.get(week[0]), s.minutes(), 0, s.priority(),
                s.status(), s.foundation(), s.reason(), s.projectMilestoneId());
    }
}
