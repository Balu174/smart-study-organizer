package com.smartstudy.question;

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
import java.util.List;
import java.util.UUID;

public final class QuestionDtos {
    private QuestionDtos() {}

    /** The fixed wording shown with every pattern view. */
    public static final String PATTERN_NOTE = "Based on past papers only. Future questions cannot be guaranteed.";

    public static final String TYPES = "MCQ|MULTI_SELECT|TRUE_FALSE|FILL_BLANK|NUMERICAL|SHORT_ANSWER|LONG_ANSWER|CODE|JOURNAL_ENTRY|ORDERING";

    public record QuestionInput(
            @NotNull(message = "Choose where this question comes from.")
            @Pattern(regexp = "PREVIOUS_YEAR|STUDENT_ADDED", message = "Choose previous-year or your own question.") String origin,
            @NotNull(message = "Choose a subject.") UUID subjectId,
            UUID unitId,
            @Size(max = 10) List<UUID> conceptIds,
            @NotNull(message = "Choose a question type.") @Pattern(regexp = TYPES, message = "Choose a question type.") String questionType,
            @DecimalMin(value = "0.25", message = "Marks must be more than 0.") @DecimalMax(value = "100", message = "At most 100 marks.") BigDecimal marks,
            @Min(value = 1950, message = "Enter a year from 1950.") @Max(value = 2100, message = "Enter a real year.") Integer examYear,
            @Size(max = 60) String examSession,
            @NotBlank(message = "Type the question.") @Size(max = 10000) String stem,
            @Size(max = 20000) String modelAnswer,
            @Min(1) @Max(5) Integer difficulty) {}

    public record ConceptRef(UUID id, String title) {}

    public record QuestionDto(UUID id, String origin, String originLabel, boolean sample, String domain, UUID subjectId,
                              String subjectName, UUID unitId, Integer unitNumber, String unitTitle, List<ConceptRef> concepts,
                              String questionType, BigDecimal marks, Integer examYear, String examSession, String stem,
                              String modelAnswer, Integer difficulty, UUID sourceDocumentId, String sourceDocumentName,
                              boolean editable, int version, Instant createdAt) {}

    public record Paper(int year, String session) {}

    public record PatternRow(UUID id, String label, int papers, int questions, BigDecimal marks, String text) {}

    public record Patterns(UUID subjectId, int totalPapers, List<Paper> papers, List<PatternRow> units, List<PatternRow> concepts,
                           int questionsWithoutUnit, String note) {}
}
