package com.smartstudy.academic;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Syllabus structure: subjects → units → topics (topics are academic concepts). */
public final class SyllabusDtos {
    private SyllabusDtos() {}

    public static final String CATEGORIES =
            "PROGRAMMING|MATHEMATICS|PHYSICS|CHEMISTRY|ACCOUNTING|BUSINESS_THEORY|BIOLOGY|ECONOMICS|LANGUAGE|GENERAL";

    public record SubjectSummary(UUID id, UUID curriculumId, String code, String name, BigDecimal credits,
                                 String category, String mapMode, int orderIndex, long unitCount, long topicCount,
                                 long topicsUnderstood) {}

    public record TopicDto(UUID id, UUID unitId, String title, String summary, String kind, int estimatedMinutes,
                           int difficulty, int orderIndex, String state, List<UUID> prerequisiteIds) {}

    public record UnitDto(UUID id, int number, String title, int orderIndex, List<TopicDto> topics) {}

    public record SubjectDetail(UUID id, UUID curriculumId, String code, String name, BigDecimal credits, String category,
                                String mapMode, String verificationStatus, int confirmationsCount, boolean editable,
                                boolean sample, List<UnitDto> units) {}

    public record SubjectInput(
            @Size(max = 30) String code,
            @NotBlank(message = "Enter the subject name.") @Size(max = 200) String name,
            @DecimalMin(value = "0", message = "Credits cannot be negative.") @DecimalMax(value = "40") BigDecimal credits,
            @Pattern(regexp = CATEGORIES, message = "Choose a category.") String category,
            @Pattern(regexp = "PREREQUISITE_GRAPH|COVERAGE", message = "Choose a map mode.") String mapMode) {}

    public record UnitInput(
            @Min(value = 1, message = "Unit numbers start at 1.") @Max(99) Integer number,
            @NotBlank(message = "Enter the unit title.") @Size(max = 300) String title) {}

    public record TopicInput(
            @NotBlank(message = "Enter the topic.") @Size(max = 300) String title,
            @Size(max = 2000) String summary,
            @Pattern(regexp = "PROCEDURAL|CONCEPTUAL|THEORY", message = "Choose a kind.") String kind,
            @Min(value = 5, message = "At least 5 minutes.") @Max(value = 600, message = "At most 600 minutes.") Integer estimatedMinutes,
            @Min(1) @Max(5) Integer difficulty) {}

    public record PrerequisiteInput(UUID prerequisiteId) {}

    /** Default map mode for a subject category (procedural/quantitative → graph, theory-heavy → coverage). */
    public static String defaultMapMode(String category) {
        return switch (category == null ? "GENERAL" : category) {
            case "PROGRAMMING", "MATHEMATICS", "PHYSICS", "CHEMISTRY", "ACCOUNTING", "ECONOMICS" -> "PREREQUISITE_GRAPH";
            default -> "COVERAGE";
        };
    }
}
