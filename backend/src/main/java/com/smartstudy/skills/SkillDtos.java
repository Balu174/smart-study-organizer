package com.smartstudy.skills;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class SkillDtos {
    private SkillDtos() {}

    // ------------------------------------------------------------------ tracks

    public record TrackSummary(UUID id, String key, String title, String category, String level, String description,
                               boolean curated, int conceptCount, int projectCount) {}

    public record TrackConcept(UUID id, String key, String title, String summary, String kind, int estimatedMinutes,
                               int difficulty, int orderIndex, List<UUID> prerequisiteIds) {}

    public record TemplateMilestone(String title, int minutes, String description, List<String> checklist, List<String> concepts) {}

    public record ProjectTemplate(UUID id, String key, String title, String description, List<TemplateMilestone> milestones) {}

    public record TrackDetail(TrackSummary track, List<TrackConcept> concepts, List<ProjectTemplate> projects) {}

    // ------------------------------------------------------------------ goals

    public record GoalInput(
            @NotBlank(message = "Say what you want to learn.") @Size(max = 200) String title,
            @Size(max = 1000) String motivation,
            @Size(max = 1000) String desiredOutcome,
            @Pattern(regexp = "NONE|BEGINNER|INTERMEDIATE|ADVANCED", message = "Choose your current level.") String currentLevel,
            @NotNull(message = "Choose how much time you have each week.") @Min(value = 15, message = "At least 15 minutes a week.")
            @Max(value = 3000, message = "At most 3000 minutes a week.") Integer weeklyMinutes,
            LocalDate targetDate,
            UUID skillTrackId,
            @Pattern(regexp = "ACTIVE|PAUSED|COMPLETED|ARCHIVED", message = "Choose a status.") String status) {}

    public record GoalDto(UUID id, String title, String motivation, String desiredOutcome, String currentLevel, int weeklyMinutes,
                          LocalDate targetDate, UUID skillTrackId, String skillTrackTitle, String status,
                          LocalDate projectedCompletionDate, String projectionReason, boolean hasRoadmap, int doneSessions,
                          int totalSessions, Instant createdAt) {}

    public record GoalSaved(GoalDto goal, String rescheduleNote) {}

    // ------------------------------------------------------------------ manual builder

    public record ConceptInput(
            @NotBlank(message = "Give the topic a name.") @Size(max = 200) String title,
            @Size(max = 2000) String summary,
            @Pattern(regexp = "PROCEDURAL|CONCEPTUAL|THEORY", message = "Choose a kind.") String kind,
            @Min(value = 5, message = "At least 5 minutes.") @Max(value = 600, message = "At most 600 minutes.") Integer estimatedMinutes,
            @Size(max = 30) List<UUID> prerequisiteIds) {}

    public record GoalConcept(UUID id, String title, String summary, String kind, int estimatedMinutes, int orderIndex,
                              List<UUID> prerequisiteIds, String state) {}

    public record OrderInput(@NotNull @Size(min = 1, max = 200) List<UUID> conceptIds) {}

    // ------------------------------------------------------------------ roadmap

    public record RoadmapRequest(@NotNull(message = "Choose how to build the roadmap.")
                                 @Pattern(regexp = "TRACK|MANUAL|AI", message = "Choose TRACK, MANUAL or AI.") String mode) {}

    public record RoadmapItem(UUID id, UUID conceptId, UUID projectMilestoneId, String activityType, String title, int minutes,
                              String status, String reason, Instant completedAt) {}

    public record RoadmapWeek(LocalDate weekStart, boolean current, int plannedMinutes, List<RoadmapItem> items) {}

    public record SkillRoadmap(UUID id, UUID goalId, String goalTitle, String generatedBy, int planVersion, int weeklyMinutes,
                               LocalDate projectedCompletionDate, String projectionReason, List<String> notes,
                               List<RoadmapWeek> weeks, int doneSessions, int totalSessions, String lastChange, int version) {}

    // ------------------------------------------------------------------ projects

    public record MilestoneInput(@NotBlank(message = "Give the milestone a title.") @Size(max = 200) String title,
                                 @Size(max = 2000) String description,
                                 @Size(max = 15) List<@NotBlank @Size(max = 300) String> checklist,
                                 @Min(10) @Max(600) Integer minutes) {}

    public record ProjectInput(UUID goalId, @Size(max = 100) String templateKey, @Size(max = 200) String title,
                               @Size(max = 2000) String description, @Valid @Size(max = 10) List<MilestoneInput> milestones) {}

    public record MilestoneDto(UUID id, int orderIndex, String title, String description, List<String> checklist,
                               List<UUID> linkedConceptIds, int minutes, String status, Submission submission,
                               List<Integer> checkedItems, Instant submittedAt, Instant completedAt) {}

    public record ProjectDto(UUID id, UUID goalId, String templateKey, String title, String description, String status,
                             List<MilestoneDto> milestones, int completedMilestones, int version, Instant createdAt) {}

    public record Submission(@Size(max = 4000) String description,
                             @Size(max = 500) @Pattern(regexp = "^$|^https?://\\S+$", message = "Use a full link starting with http:// or https://.") String link,
                             @Size(max = 20000) String text) {}

    public record SelfCheck(@NotNull @Size(max = 15) List<@Min(0) @Max(14) Integer> checkedItems) {}

    /** {@code newlyCompleted} is true only the first time a milestone is completed (completion is idempotent). */
    public record MilestoneResult(MilestoneDto milestone, boolean newlyCompleted, String message) {}

    public record StatusInput(@NotNull @Pattern(regexp = "ACTIVE|COMPLETED|ARCHIVED", message = "Choose a status.") String status) {}
}
