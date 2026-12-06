package com.smartstudy.planner;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.planner.PlanModels.PlanConcept;
import com.smartstudy.planner.PlanModels.PlanResult;
import com.smartstudy.planner.PlanModels.PlannedItem;
import com.smartstudy.planner.SkillPlanner.MilestoneSlot;
import com.smartstudy.planner.SkillPlanner.SkillInput;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SkillPlannerTest {

    static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);
    final SkillPlanner planner = new SkillPlanner();

    static PlanConcept concept(UUID id, String title, int order, int minutes, String state, UUID... pre) {
        return new PlanConcept(id, title, null, 0, null, order, minutes, state, 0, null, 1.0, false, null, Set.of(pre), 0);
    }

    @Test
    void prerequisitesComeFirstEvenWhenListedLater() {
        UUID loops = UUID.randomUUID();
        UUID cond = UUID.randomUUID();
        UUID vars = UUID.randomUUID();
        PlanResult r = planner.plan(new SkillInput(MONDAY, 120, null, List.of(
                concept(loops, "Loops", 0, 60, "NOT_STARTED", cond),
                concept(cond, "Conditionals", 1, 60, "NOT_STARTED", vars),
                concept(vars, "Variables", 2, 60, "NOT_STARTED")), List.of()));
        List<UUID> order = r.items().stream().map(PlannedItem::conceptId).distinct().toList();
        assertThat(order).containsExactly(vars, cond, loops);
    }

    @Test
    void weeksNeverExceedEightyFivePercentOfWeeklyTime() {
        List<PlanConcept> cs = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            cs.add(concept(UUID.randomUUID(), "Topic " + i, i, 90, "NOT_STARTED"));
        }
        PlanResult r = planner.plan(new SkillInput(MONDAY, 200, null, cs, List.of()));
        Map<LocalDate, Integer> perWeek = new HashMap<>();
        r.items().forEach(i -> perWeek.merge(i.date(), i.minutes(), Integer::sum));
        assertThat(perWeek.values()).allMatch(m -> m <= 170);
        assertThat(perWeek.keySet()).allMatch(d -> d.getDayOfWeek() == MONDAY.getDayOfWeek());
        assertThat(r.items().stream().mapToInt(PlannedItem::minutes).sum()).isEqualTo(8 * 90);
    }

    @Test
    void milestoneIsPlacedRightAfterItsLinkedTopics() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        UUID m = UUID.randomUUID();
        PlanResult r = planner.plan(new SkillInput(MONDAY, 300, null, List.of(
                concept(a, "A", 0, 60, "NOT_STARTED"),
                concept(b, "B", 1, 60, "NOT_STARTED", a),
                concept(c, "C", 2, 60, "NOT_STARTED", b)),
                List.of(new MilestoneSlot(m, "Mini project", 90, Set.of(a, b)))));
        List<String> types = r.items().stream().map(i -> i.projectMilestoneId() != null ? "P" : i.title().substring(0, 1)).toList();
        int lastB = types.lastIndexOf("B");
        int firstP = types.indexOf("P");
        int firstC = types.indexOf("C");
        assertThat(firstP).isEqualTo(lastB + 1);
        assertThat(firstC).isGreaterThan(firstP);
        assertThat(r.items().stream().filter(i -> m.equals(i.projectMilestoneId())).mapToInt(PlannedItem::minutes).sum()).isEqualTo(90);
    }

    @Test
    void masteredTopicsNeedLittleAndDoneMinutesCount() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        PlanResult r = planner.plan(new SkillInput(MONDAY, 120, null, List.of(
                concept(a, "A", 0, 60, "MASTERED"),
                new PlanConcept(b, "B", null, 0, null, 1, 100, "NOT_STARTED", 0, null, 1.0, false, null, Set.of(), 40)), List.of()));
        assertThat(r.items().stream().filter(i -> a.equals(i.conceptId()))).isEmpty();   // 10% of 60 = 6 min: under 10, skipped
        assertThat(r.items().stream().filter(i -> b.equals(i.conceptId())).mapToInt(PlannedItem::minutes).sum()).isEqualTo(60);
    }

    @Test
    void projectionExplainsTheFinishDateAndWhatTheTargetNeeds() {
        List<PlanConcept> cs = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            cs.add(concept(UUID.randomUUID(), "T" + i, i, 100, "NOT_STARTED"));
        }
        SkillInput in = new SkillInput(MONDAY, 100, MONDAY.plusWeeks(3), cs, List.of());
        PlanResult r = planner.plan(in);
        SkillPlanner.Projection p = SkillPlanner.projection(in, r.items());
        LocalDate last = r.items().stream().map(PlannedItem::date).max(LocalDate::compareTo).orElseThrow();
        assertThat(p.completionDate()).isEqualTo(last.plusDays(6));
        assertThat(p.reason()).startsWith("At 100 minutes a week this takes about").contains("To finish by").contains("minutes a week.");
    }

    @Test
    void emptyRoadmapSaysNothingIsLeft() {
        SkillInput in = new SkillInput(MONDAY, 100, null, List.of(), List.of());
        assertThat(SkillPlanner.projection(in, List.of()).reason()).isEqualTo("Nothing is left to schedule in this roadmap.");
    }
}
