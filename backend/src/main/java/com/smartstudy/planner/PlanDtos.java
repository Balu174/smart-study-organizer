package com.smartstudy.planner;

import com.smartstudy.planner.PlanModels.PlanSummary;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PlanDtos {
    private PlanDtos() {}

    public record GenerateInput(
            @Pattern(regexp = "DEEP_LEARNING|EXAM_PREPARATION|EXAM_SPRINT", message = "Choose a mode.") String mode,
            Map<DayOfWeek, @Min(0) @Max(600) Integer> minutesOverrides) {}

    public record ItemPatch(
            @Pattern(regexp = "PENDING|IN_PROGRESS|DONE|SKIPPED", message = "Choose a status.") String status,
            @Min(0) @Max(1440) Integer actualMinutes) {}

    public record ItemDto(UUID id, UUID conceptId, String activityType, String title, LocalDate date, int minutes, String priority,
                          String status, boolean foundation, String reason, Integer actualMinutes, Instant completedAt) {}

    public record DayDto(LocalDate date, boolean today, boolean revisionDay, int plannedMinutes, List<ItemDto> items) {}

    public record ChangeDto(UUID id, String trigger, String summary, boolean requiresAcceptance, Boolean accepted,
                            Instant createdAt, Instant decidedAt) {}

    public record PlanDto(UUID id, UUID examId, String examName, String subjectName, LocalDate examDate, long daysLeft, String mode,
                          String suggestedMode, int planVersion, String generatedBy, PlanSummary summary, List<DayDto> days,
                          List<ItemDto> setAside, ChangeDto pendingChange, Map<DayOfWeek, Integer> minutesOverrides,
                          int doneSessions, int totalSessions, int version) {}

    public record ItemResult(ItemDto item, ChangeDto change) {}

    public record TopicReadiness(UUID conceptId, String title, int unitNumber, double weight, int masteryPercent,
                                 int readinessPercent, Integer examStylePercent, String state) {}

    /** Readiness and mastery are reported side by side and never merged into one number. */
    public record ReadinessDto(UUID examId, int readinessPercent, int masteryPercent, boolean weightsAssumed, String note,
                               List<TopicReadiness> topics) {}
}
