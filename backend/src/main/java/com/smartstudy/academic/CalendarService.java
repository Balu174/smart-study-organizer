package com.smartstudy.academic;

import com.smartstudy.academic.ExamDtos.CalendarItem;
import com.smartstudy.academic.ExamDtos.MarksComponentDto;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.user.service.UserCalendar;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Academic calendar (student events + exams) and per-subject marks distribution. */
@Service
public class CalendarService {

    private final CalendarRepository repo;
    private final CurriculumAccess access;
    private final AcademicProfileService profiles;
    private final UserCalendar userCalendar;

    public CalendarService(CalendarRepository repo, CurriculumAccess access, AcademicProfileService profiles,
                           UserCalendar userCalendar) {
        this.repo = repo;
        this.access = access;
        this.profiles = profiles;
        this.userCalendar = userCalendar;
    }

    /** Defaults to the current month in the student's timezone when no range is given. */
    public List<CalendarItem> between(UUID userId, LocalDate from, LocalDate to) {
        LocalDate today = userCalendar.today(userId);
        LocalDate start = from != null ? from : today.withDayOfMonth(1);
        LocalDate end = to != null ? to : start.plusMonths(1).minusDays(1);
        if (end.isBefore(start)) {
            throw ValidationException.forField("to", "The end date must be on or after the start date.");
        }
        if (ChronoUnit.DAYS.between(start, end) > 400) {
            throw ValidationException.forField("to", "Choose a range of at most about a year.");
        }
        return repo.between(userId, start, end);
    }

    @Transactional
    public UUID addEvent(UUID userId, ExamDtos.EventInput in) {
        validate(userId, in);
        return repo.insertEvent(userId, profiles.requireActive(userId).id(), in, null, false);
    }

    @Transactional
    public void updateEvent(UUID userId, UUID id, int version, ExamDtos.EventInput in) {
        if (!repo.eventExists(userId, id)) {
            throw new NotFoundException("The event");
        }
        validate(userId, in);
        if (repo.updateEvent(userId, id, version, in) == 0) {
            throw ConflictException.versionMismatch();
        }
    }

    @Transactional
    public void deleteEvent(UUID userId, UUID id) {
        if (repo.deleteEvent(userId, id) == 0) {
            throw new NotFoundException("The event");
        }
    }

    public List<MarksComponentDto> marks(UUID userId, UUID subjectId) {
        access.readableBySubject(userId, subjectId);
        return repo.marks(userId, subjectId);
    }

    @Transactional
    public List<MarksComponentDto> replaceMarks(UUID userId, UUID subjectId, List<ExamDtos.MarksComponentInput> components) {
        access.readableBySubject(userId, subjectId);
        validateMarks(components);
        repo.replaceMarks(userId, subjectId, components, null, false);
        return repo.marks(userId, subjectId);
    }

    public static void validateMarks(List<ExamDtos.MarksComponentInput> components) {
        BigDecimal total = components.stream().map(c -> c.weightPercent() == null ? BigDecimal.ZERO : c.weightPercent())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw ValidationException.forField("components", "The weights add up to more than 100% ("
                    + total.stripTrailingZeros().toPlainString() + "%).");
        }
    }

    private void validate(UUID userId, ExamDtos.EventInput in) {
        if (in.endDate() != null && in.endDate().isBefore(in.startDate())) {
            throw ValidationException.forField("endDate", "The end date must be on or after the start date.");
        }
        if (in.subjectId() != null) {
            access.readableBySubject(userId, in.subjectId());
        }
    }
}
