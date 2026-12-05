package com.smartstudy.document;

import com.smartstudy.academic.ExamDtos.MarksComponentInput;
import com.smartstudy.academic.ExamDtos.PatternSection;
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

/** Documents, extraction jobs and the editable extraction draft shown on the Review screen. */
public final class DocumentDtos {
    private DocumentDtos() {}

    public static final String DOC_TYPES =
            "SYLLABUS|ACADEMIC_CALENDAR|MARKS_DISTRIBUTION|EXAM_GUIDELINES|PREVIOUS_YEAR_PAPER|NOTES|OTHER";

    public record DocumentDto(UUID id, String docType, String originalFilename, String mimeType, long sizeBytes,
                              String sourceDescription, Integer semesterNo, String academicYear, int version,
                              String verificationStatus, String visibility, Integer pageCount, Boolean textExtractable,
                              UUID supersedesDocumentId, UUID curriculumId, String extractionStatus, Instant createdAt,
                              Instant updatedAt) {}

    /** The latest extraction of a document. {@code draft} is what the student reviews and edits before confirming. */
    public record ExtractionDto(UUID jobId, UUID documentId, String docType, String status, String method,
                                Boolean textExtractable, String sourceText, Draft draft, List<String> notes,
                                String errorCode, String errorMessage, int version, Instant updatedAt) {}

    /** What confirming wrote, so the UI can say "Added 5 subjects, 3 events…". */
    public record ConfirmResult(int subjects, int units, int topics, int events, int marksSubjects, int exams,
                                int examsUpdated, int questions) {}

    // ---- The draft. Every item may carry a confidence and a short source excerpt (filled by AI later). ----

    public record Draft(
            @Valid @Size(max = 60) List<DraftSubject> subjects,
            @Valid @Size(max = 200) List<DraftEvent> events,
            @Valid @Size(max = 60) List<DraftMarks> marks,
            @Valid @Size(max = 60) List<DraftExam> exams,
            @Valid @Size(max = 300) List<DraftQuestion> questions) {

        public static Draft empty() {
            return new Draft(List.of(), List.of(), List.of(), List.of(), List.of());
        }

        public List<DraftSubject> subjectsOrEmpty() {
            return subjects == null ? List.of() : subjects;
        }

        public List<DraftEvent> eventsOrEmpty() {
            return events == null ? List.of() : events;
        }

        public List<DraftMarks> marksOrEmpty() {
            return marks == null ? List.of() : marks;
        }

        public List<DraftExam> examsOrEmpty() {
            return exams == null ? List.of() : exams;
        }

        public List<DraftQuestion> questionsOrEmpty() {
            return questions == null ? List.of() : questions;
        }

        public boolean isEmpty() {
            return subjectsOrEmpty().isEmpty() && eventsOrEmpty().isEmpty() && marksOrEmpty().isEmpty()
                    && examsOrEmpty().isEmpty() && questionsOrEmpty().isEmpty();
        }
    }

    public record DraftSubject(
            @Size(max = 30) String code,
            @NotBlank(message = "Enter the subject name.") @Size(max = 200) String name,
            @DecimalMin("0") @DecimalMax("40") BigDecimal credits,
            @Pattern(regexp = com.smartstudy.academic.SyllabusDtos.CATEGORIES, message = "Choose a category.") String category,
            @Valid @Size(max = 30) List<DraftUnit> units,
            @Pattern(regexp = "HIGH|MEDIUM|LOW") String confidence,
            @Size(max = 500) String sourceExcerpt) {}

    public record DraftUnit(
            @Min(1) @Max(99) Integer number,
            @NotBlank(message = "Enter the unit title.") @Size(max = 300) String title,
            @Size(max = 80) List<@NotBlank(message = "A topic cannot be empty.") @Size(max = 300) String> topics) {}

    public record DraftEvent(
            @NotNull @Pattern(regexp = "INTERNAL_EXAM|SEMESTER_EXAM|ASSIGNMENT_DUE|PRACTICAL_DUE|HOLIDAY|TERM_START|TERM_END|OTHER",
                    message = "Choose the event type.") String eventType,
            @NotBlank(message = "Enter a title.") @Size(max = 200) String title,
            @NotNull(message = "Enter the start date.") LocalDate startDate,
            LocalDate endDate,
            @Size(max = 200) String subjectName,
            @Pattern(regexp = "HIGH|MEDIUM|LOW") String confidence,
            @Size(max = 500) String sourceExcerpt) {}

    public record DraftMarks(
            @NotBlank(message = "Enter the subject.") @Size(max = 200) String subjectName,
            @Valid @NotNull @Size(min = 1, max = 12) List<MarksComponentInput> components,
            @Pattern(regexp = "HIGH|MEDIUM|LOW") String confidence,
            @Size(max = 500) String sourceExcerpt) {}

    public record DraftExam(
            @NotBlank(message = "Give the exam a name.") @Size(max = 120) String name,
            @NotNull @Pattern(regexp = "INTERNAL|SEMESTER_END|PRACTICAL|OTHER", message = "Choose the exam type.") String examKind,
            @NotBlank(message = "Enter the subject.") @Size(max = 200) String subjectName,
            @NotNull(message = "Enter the exam date.") LocalDate examDate,
            LocalTime startTime,
            @Min(5) @Max(600) Integer durationMinutes,
            @Min(1) @Max(1000) Integer totalMarks,
            @Valid @Size(max = 10) List<PatternSection> pattern,
            @Size(max = 30) List<@Min(1) @Max(99) Integer> unitNumbers,
            @Pattern(regexp = "HIGH|MEDIUM|LOW") String confidence,
            @Size(max = 500) String sourceExcerpt) {}

    public record DraftQuestion(
            @NotBlank(message = "Enter the subject.") @Size(max = 200) String subjectName,
            @Min(1) @Max(99) Integer unitNumber,
            @NotBlank(message = "Enter the question text.") @Size(max = 5000) String stem,
            @NotNull @Pattern(regexp = "SHORT_ANSWER|LONG_ANSWER|NUMERICAL|JOURNAL_ENTRY", message = "Choose the question type.")
            String questionType,
            @DecimalMin(value = "0.5", message = "Marks must be at least 0.5.") @DecimalMax("100") BigDecimal marks,
            @NotNull(message = "A previous-year question needs its exam year.") @Min(1950) @Max(2100) Integer examYear,
            @Size(max = 60) String examSession,
            @Pattern(regexp = "HIGH|MEDIUM|LOW") String confidence,
            @Size(max = 500) String sourceExcerpt) {}
}
