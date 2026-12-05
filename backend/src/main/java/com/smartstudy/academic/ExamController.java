package com.smartstudy.academic;

import com.smartstudy.academic.ExamDtos.CalendarItem;
import com.smartstudy.academic.ExamDtos.ExamDto;
import com.smartstudy.academic.ExamDtos.MarksComponentDto;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/academic")
@Tag(name = "Exams, calendar and marks")
public class ExamController {

    private final ExamService exams;
    private final CalendarService calendar;
    private final CurrentUser currentUser;

    public ExamController(ExamService exams, CalendarService calendar, CurrentUser currentUser) {
        this.exams = exams;
        this.calendar = calendar;
        this.currentUser = currentUser;
    }

    @GetMapping("/exams")
    public List<ExamDto> exams(@RequestParam(defaultValue = "false") boolean includePast) {
        return exams.list(currentUser.id(), includePast);
    }

    @PostMapping("/exams")
    @ResponseStatus(HttpStatus.CREATED)
    public ExamDto createExam(@Valid @RequestBody ExamDtos.ExamInput body) {
        return exams.create(currentUser.id(), body);
    }

    @GetMapping("/exams/{id}")
    public ExamDto exam(@PathVariable UUID id) {
        return exams.get(currentUser.id(), id);
    }

    @PutMapping("/exams/{id}")
    @Operation(summary = "Update an exam. Send the version you edited in the If-Match header.")
    public ExamDto updateExam(@PathVariable UUID id, @RequestHeader("If-Match") int version,
                              @Valid @RequestBody ExamDtos.ExamInput body) {
        return exams.update(currentUser.id(), id, version, body);
    }

    @PatchMapping("/exams/{id}/status")
    public ExamDto setStatus(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        String status = body.get("status");
        if (status == null) {
            throw ValidationException.forField("status", "Send a status.");
        }
        return exams.setStatus(currentUser.id(), id, status);
    }

    @DeleteMapping("/exams/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteExam(@PathVariable UUID id) {
        exams.delete(currentUser.id(), id);
    }

    @GetMapping("/calendar")
    @Operation(summary = "Your events and exams between two dates (default: this month in your timezone)")
    public List<CalendarItem> calendar(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return calendar.between(currentUser.id(), from, to);
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, UUID> addEvent(@Valid @RequestBody ExamDtos.EventInput body) {
        return Map.of("id", calendar.addEvent(currentUser.id(), body));
    }

    @PutMapping("/events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateEvent(@PathVariable UUID id, @RequestHeader("If-Match") int version,
                            @Valid @RequestBody ExamDtos.EventInput body) {
        calendar.updateEvent(currentUser.id(), id, version, body);
    }

    @DeleteMapping("/events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEvent(@PathVariable UUID id) {
        calendar.deleteEvent(currentUser.id(), id);
    }

    @GetMapping("/subjects/{id}/marks")
    public List<MarksComponentDto> marks(@PathVariable UUID id) {
        return calendar.marks(currentUser.id(), id);
    }

    @PutMapping("/subjects/{id}/marks")
    public List<MarksComponentDto> replaceMarks(@PathVariable UUID id, @Valid @RequestBody ExamDtos.MarksInput body) {
        return calendar.replaceMarks(currentUser.id(), id, body.components());
    }
}
