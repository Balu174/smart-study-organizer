package com.smartstudy.planner;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.planner.PlanModels.PlanConcept;
import com.smartstudy.planner.PlanModels.PlanInput;
import com.smartstudy.planner.PlanModels.PlanResult;
import com.smartstudy.planner.PlanModels.PlannedItem;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Planner acceptance criteria (M.5), with a fixed clock so results are reproducible. */
class ExamPlannerTest {

    // Saturday 5 Dec 2026, 10:00 in Kolkata
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T04:30:00Z"), ZoneId.of("Asia/Kolkata"));
    static final LocalDate TODAY = LocalDate.now(CLOCK);

    final ExamPlanner planner = new ExamPlanner();

    static PlanConcept concept(String title, int unit, int order, int minutes, String state, double weight, UUID... prereqs) {
        return new PlanConcept(UUID.nameUUIDFromBytes(title.getBytes()), title, UUID.nameUUIDFromBytes(("u" + unit).getBytes()), unit,
                "Unit " + unit, order, minutes, state, 0, null, weight, false, null, Set.of(prereqs), 0);
    }

    static Map<DayOfWeek, Integer> everyDay(int minutes) {
        Map<DayOfWeek, Integer> m = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) {
            m.put(d, minutes);
        }
        return m;
    }

    static PlanInput input(int daysUntilExam, String mode, List<PlanConcept> concepts, int minutesPerDay, Set<DayOfWeek> rest) {
        return new PlanInput(TODAY, TODAY.plusDays(daysUntilExam), mode, "ACCOUNTING", concepts, everyDay(minutesPerDay), rest, 90,
                true, false, Map.of());
    }

    List<PlanConcept> chain() {
        PlanConcept journal = concept("Journal entries", 1, 0, 90, "NOT_STARTED", 1);
        PlanConcept ledger = concept("Ledger posting", 1, 1, 90, "NOT_STARTED", 1, journal.id());
        PlanConcept trial = concept("Trial balance", 2, 0, 90, "NOT_STARTED", 1, ledger.id());
        PlanConcept depreciation = concept("Depreciation", 2, 1, 60, "NEEDS_PRACTICE", 1);
        return List.of(trial, depreciation, ledger, journal);   // deliberately not in order
    }

    @Test
    void planFitsTheAvailableMinutesWithSlackAndUsesShortSessions() {
        PlanResult r = planner.plan(input(14, PlanModels.PREP, chain(), 60, Set.of(DayOfWeek.SUNDAY)));
        Map<LocalDate, Integer> perDay = r.items().stream().filter(i -> i.date() != null)
                .collect(Collectors.groupingBy(PlannedItem::date, Collectors.summingInt(PlannedItem::minutes)));
        perDay.forEach((day, minutes) -> assertThat(minutes).as(day.toString()).isLessThanOrEqualTo(51)); // 60 − 15%
        assertThat(perDay.keySet()).noneMatch(d -> d.getDayOfWeek() == DayOfWeek.SUNDAY);
        assertThat(perDay.keySet()).allMatch(d -> !d.isBefore(TODAY) && d.isBefore(TODAY.plusDays(14)));
        assertThat(r.items()).allMatch(i -> i.minutes() >= 25 && i.minutes() <= 180);
        assertThat(r.items()).filteredOn(i -> !"MOCK_EXAM".equals(i.activityType())).allMatch(i -> i.minutes() <= 50);
    }

    @Test
    void lastStudyDaysAreReservedForRevisionAndOneMockExamIsIncluded() {
        PlanResult r = planner.plan(input(14, PlanModels.PREP, chain(), 120, Set.of()));
        List<LocalDate> revision = r.summary().revisionDays();
        assertThat(revision).containsExactly(TODAY.plusDays(12), TODAY.plusDays(13));
        assertThat(r.items()).filteredOn(i -> revision.contains(i.date())).isNotEmpty()
                .allMatch(i -> "REVISION".equals(i.activityType()));
        assertThat(r.items()).filteredOn(i -> "MOCK_EXAM".equals(i.activityType())).hasSize(1)
                .allMatch(i -> i.date().isBefore(revision.get(0)));
        // fewer than 4 days left: no mock exam
        PlanResult close = planner.plan(input(3, PlanModels.SPRINT, chain(), 120, Set.of()));
        assertThat(close.items()).noneMatch(i -> "MOCK_EXAM".equals(i.activityType()));
    }

    @Test
    void prerequisitesAreScheduledBeforeDependants() {
        PlanResult r = planner.plan(input(20, PlanModels.PREP, chain(), 90, Set.of()));
        List<String> order = r.items().stream().filter(i -> i.conceptId() != null && "PENDING".equals(i.status()))
                .map(PlannedItem::title).toList();
        assertThat(order.indexOf("Journal entries — learn")).isLessThan(order.indexOf("Ledger posting — learn"));
        assertThat(order.indexOf("Ledger posting — practice")).isLessThan(order.indexOf("Trial balance — learn"));
        // and by date as well
        LocalDate journal = dateOf(r, "Journal entries — learn");
        LocalDate trial = dateOf(r, "Trial balance — learn");
        assertThat(journal).isBeforeOrEqualTo(trial);
    }

    @Test
    void notEnoughTimeTriagesAndReportsWhatWasSetAside() {
        List<PlanConcept> concepts = new ArrayList<>(chain());
        concepts.add(concept("Bank reconciliation", 3, 0, 120, "NOT_STARTED", 0.5));
        concepts.add(concept("Single entry", 3, 1, 120, "NOT_STARTED", 0.5));
        PlanResult r = planner.plan(input(5, PlanModels.PREP, concepts, 60, Set.of()));
        assertThat(r.summary().requiredMinutes()).isGreaterThan(r.summary().availableMinutes());
        List<PlannedItem> aside = r.items().stream().filter(i -> "DEPRIORITISED".equals(i.status())).toList();
        assertThat(aside).isNotEmpty().allMatch(i -> i.date() == null && i.reason() != null && !i.reason().isBlank());
        assertThat(r.summary().deprioritised()).isNotEmpty();
        assertThat(r.summary().options()).extracting(PlanModels.TriageOption::code)
                .containsExactly("ADD_MINUTES", "SWITCH_TO_SPRINT", "KEEP");
        assertThat(r.summary().notes()).anyMatch(n -> n.contains("set aside (not deleted)"));
        // Lower-weight topics are set aside before higher-weight ones
        assertThat(aside).extracting(PlannedItem::title).anyMatch(t -> t.startsWith("Bank reconciliation") || t.startsWith("Single entry"));
        // Every concept is either planned or listed — nothing is dropped silently
        Set<UUID> covered = r.items().stream().map(PlannedItem::conceptId).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        assertThat(covered).containsAll(concepts.stream().map(PlanConcept::id).toList());
    }

    @Test
    void stateReducesEffortAndModeChangesTheMix() {
        PlanConcept mastered = concept("Mastered topic", 1, 0, 100, "MASTERED", 1);
        PlanConcept fresh = concept("New topic", 1, 1, 100, "NOT_STARTED", 1);
        PlanResult prep = planner.plan(input(20, PlanModels.PREP, List.of(mastered, fresh), 120, Set.of()));
        // MASTERED → 10% (quick revision), rounded up to one 25-minute session
        assertThat(prep.items()).filteredOn(i -> mastered.id().equals(i.conceptId())).singleElement()
                .matches(i -> "REVISION".equals(i.activityType()) && i.minutes() == 25);
        assertThat(minutesFor(prep, fresh.id())).isBetween(100, 110);

        PlanResult deep = planner.plan(input(20, PlanModels.DEEP, List.of(mastered, fresh), 120, Set.of()));
        assertThat(minutesFor(deep, fresh.id())).isGreaterThan(minutesFor(prep, fresh.id()));

        PlanResult sprint = planner.plan(input(20, PlanModels.SPRINT, List.of(fresh), 120, Set.of()));
        int learn = sprint.items().stream().filter(i -> "CONCEPT_LEARNING".equals(i.activityType())).mapToInt(PlannedItem::minutes).sum();
        int practice = sprint.items().stream().filter(i -> "PROBLEM_SOLVING".equals(i.activityType())).mapToInt(PlannedItem::minutes).sum();
        assertThat(practice).isGreaterThan(learn);
    }

    @Test
    void shortStudyDaysStillGetSessionsThatFit() {
        // 30 minutes a day → 25 usable: every session must be 25 minutes, and no 25-minute "mock exam"
        PlanResult r = planner.plan(input(14, PlanModels.PREP, chain(), 30, Set.of()));
        assertThat(r.items()).filteredOn(i -> "PENDING".equals(i.status())).isNotEmpty().allMatch(i -> i.minutes() == 25);
        assertThat(r.items()).noneMatch(i -> "MOCK_EXAM".equals(i.activityType()));
        assertThat(r.summary().notes()).anyMatch(n -> n.contains("room for a mock exam"));
        assertThat(r.items()).filteredOn(i -> "PENDING".equals(i.status())).extracting(PlannedItem::title)
                .contains("Journal entries — learn");
    }

    @Test
    void samePlanForSameInput() {
        PlanInput in = input(10, PlanModels.PREP, chain(), 75, Set.of(DayOfWeek.SUNDAY));
        assertThat(planner.plan(in)).isEqualTo(planner.plan(in));
    }

    @Test
    void suggestedModeDependsOnDaysLeft() {
        assertThat(ExamPlanner.suggestMode(3, 5)).isEqualTo(PlanModels.SPRINT);
        assertThat(ExamPlanner.suggestMode(5, 5)).isEqualTo(PlanModels.SPRINT);
        assertThat(ExamPlanner.suggestMode(14, 5)).isEqualTo(PlanModels.PREP);
        assertThat(ExamPlanner.suggestMode(30, 5)).isEqualTo(PlanModels.DEEP);
    }

    @Test
    void readinessIsSeparateFromMasteryAndPenalisesMissingExamPractice() {
        assertThat(Readiness.topic(0.8, null)).isEqualTo(0.6, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(Readiness.topic(0.8, 0.4)).isEqualTo(0.6, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(Readiness.topic(0.8, 1.0)).isEqualTo(0.9, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(Readiness.weightedAverage(List.of(new Readiness.Weighted(2, 1.0), new Readiness.Weighted(1, 0.4))))
                .isEqualTo(0.8, org.assertj.core.data.Offset.offset(1e-9));
    }

    private static int minutesFor(PlanResult r, UUID id) {
        return r.items().stream().filter(i -> id.equals(i.conceptId())).mapToInt(PlannedItem::minutes).sum();
    }

    private static LocalDate dateOf(PlanResult r, String title) {
        return r.items().stream().filter(i -> i.title().equals(title)).findFirst().orElseThrow().date();
    }
}
