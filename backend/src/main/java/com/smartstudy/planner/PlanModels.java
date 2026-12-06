package com.smartstudy.planner;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Inputs and outputs of the planners (plain records, no database). */
public final class PlanModels {
    private PlanModels() {}

    public static final String DEEP = "DEEP_LEARNING";
    public static final String PREP = "EXAM_PREPARATION";
    public static final String SPRINT = "EXAM_SPRINT";
    public static final String SKILL = "SKILL";

    /** One topic to plan, with the student's current state for it. */
    public record PlanConcept(UUID id, String title, UUID unitId, int unitNumber, String unitTitle, int orderIndex,
                              int estimatedMinutes, String state, double masteryScore, Double examStylePerformance,
                              double weight, boolean foundation, String foundationFor, Set<UUID> prerequisites,
                              int doneMinutes) {

        public double readiness() {
            return Readiness.topic(masteryScore, examStylePerformance);
        }
    }

    public record PlanInput(LocalDate today, LocalDate examDate, String mode, String subjectCategory, List<PlanConcept> concepts,
                            Map<DayOfWeek, Integer> minutesByDay, Set<DayOfWeek> restDays, Integer examDurationMinutes,
                            boolean weightsAssumed, boolean portionsAssumed, Map<LocalDate, Integer> usedMinutesByDate) {}

    public record PlannedItem(UUID conceptId, String activityType, String title, LocalDate date, int minutes, int orderIndex,
                              String priority, String status, boolean foundation, String reason, UUID projectMilestoneId) {

        public PlannedItem(UUID conceptId, String activityType, String title, LocalDate date, int minutes, int orderIndex,
                           String priority, String status, boolean foundation, String reason) {
            this(conceptId, activityType, title, date, minutes, orderIndex, priority, status, foundation, reason, null);
        }

        public PlannedItem withOrder(int index) {
            return new PlannedItem(conceptId, activityType, title, date, minutes, index, priority, status, foundation, reason,
                    projectMilestoneId);
        }
    }

    public record TriageOption(String code, String label, Integer minutesPerDay) {}

    /** Stored as the roadmap's {@code triage_summary}: notes, the time budget and what was set aside. */
    public record PlanSummary(List<String> notes, int requiredMinutes, int availableMinutes, List<String> deprioritised,
                              List<TriageOption> options, List<LocalDate> revisionDays, String suggestedMode) {}

    public record PlanResult(List<PlannedItem> items, PlanSummary summary) {}
}
