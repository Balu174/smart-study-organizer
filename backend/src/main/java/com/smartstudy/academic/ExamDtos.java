package com.smartstudy.academic;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class ExamDtos {
    private ExamDtos() {}

    /** One section of an exam paper, e.g. "Part B: answer any 5 of 8, 10 marks each". */
    public record PatternSection(
            @NotBlank @Size(max = 60) String name,
            @Min(1) @Max(100) int questionCount,
            @DecimalMin("0.5") @DecimalMax("100") BigDecimal marksEach,
            @Min(1) @Max(100) Integer attemptAny) {}

    public record ExamInput(
            @NotBlank(message = "Give the exam a name, e.g. Internal 1.") @Size(max = 120) String name,
            @NotNull @Pattern(regexp = "INTERNAL|SEMESTER_END|PRACTICAL|OTHER", message = "Choose the exam type.") String examKind,
            @NotNull(message = "Choose the subject.") UUID subjectId,
            @NotNull(message = "Choose the exam date.") LocalDate examDate,
            LocalTime startTime,
            @Min(value = 5, message = "At least 5 minutes.") @Max(600) Integer durationMinutes,
            @Min(value = 1, message = "Total marks must be at least 1.") @Max(1000) Integer totalMarks,
            @Valid @Size(max = 10) List<PatternSection> pattern,
            @Size(max = 100) List<UUID> unitIds,
            @Size(max = 300) List<UUID> topicIds,
            UUID sourceDocumentId) {}

    public record Portions(List<UUID> unitIds, List<UUID> topicIds, List<String> labels) {}

    public record ExamDto(UUID id, String name, String examKind, UUID subjectId, String subjectName, LocalDate examDate,
                          LocalTime startTime, Integer durationMinutes, Integer totalMarks, List<PatternSection> pattern,
                          Portions portions, String verificationStatus, String status, long daysLeft, boolean sample,
                          UUID sourceDocumentId, int version, Instant updatedAt) {}

    public record EventInput(
            @NotNull @Pattern(regexp = "INTERNAL_EXAM|SEMESTER_EXAM|ASSIGNMENT_DUE|PRACTICAL_DUE|HOLIDAY|TERM_START|TERM_END|OTHER",
                    message = "Choose the event type.") String eventType,
            @NotBlank(message = "Enter a title.") @Size(max = 200) String title,
            @NotNull(message = "Choose the start date.") LocalDate startDate,
            LocalDate endDate,
            UUID subjectId,
            @Size(max = 1000) String notes) {}

    /** One calendar entry: a student event or an exam (exams are edited on the exam page). */
    public record CalendarItem(UUID id, String kind, String eventType, String title, LocalDate startDate, LocalDate endDate,
                               UUID subjectId, String subjectName, String verificationStatus, String source, boolean sample,
                               UUID examId, String notes, int version) {}

    public record MarksComponentInput(
            @NotNull @Pattern(regexp = "INTERNAL_1|INTERNAL_2|ASSIGNMENT|PRACTICAL|SEMESTER_END|OTHER") String component,
            @Size(max = 60) String label,
            @Min(value = 1, message = "Max marks must be at least 1.") @Max(1000) int maxMarks,
            @DecimalMin(value = "0", message = "Weight cannot be negative.") @DecimalMax(value = "100") BigDecimal weightPercent) {}

    public record MarksComponentDto(UUID id, String component, String label, int maxMarks, BigDecimal weightPercent,
                                    String verificationStatus, boolean sample) {}

    public record MarksInput(@Valid @NotNull @Size(max = 12) List<MarksComponentInput> components) {}
}
