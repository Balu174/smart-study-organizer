package com.smartstudy.academic;

import com.smartstudy.academic.ExamDtos.ExamDto;
import com.smartstudy.academic.ExamDtos.ExamInput;
import com.smartstudy.academic.ExamRepository.ExamRow;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.user.service.UserCalendar;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Exams with their portions. Changing the date or portions publishes {@link ExamChangedEvent}. */
@Service
public class ExamService {

    private final ExamRepository repo;
    private final CurriculumAccess access;
    private final AcademicProfileService profiles;
    private final UserCalendar calendar;
    private final ApplicationEventPublisher events;

    public ExamService(ExamRepository repo, CurriculumAccess access, AcademicProfileService profiles, UserCalendar calendar,
                       ApplicationEventPublisher events) {
        this.repo = repo;
        this.access = access;
        this.profiles = profiles;
        this.calendar = calendar;
        this.events = events;
    }

    public List<ExamDto> list(UUID userId, boolean includePast) {
        LocalDate today = calendar.today(userId);
        return repo.list(userId, includePast, today).stream().map(e -> toDto(e, today)).toList();
    }

    public ExamDto get(UUID userId, UUID id) {
        return toDto(require(userId, id), calendar.today(userId));
    }

    public ExamRow require(UUID userId, UUID id) {
        return repo.find(userId, id).orElseThrow(() -> new NotFoundException("The exam"));
    }

    @Transactional
    public ExamDto create(UUID userId, ExamInput in) {
        return create(userId, in, "STUDENT_UPLOADED", false);
    }

    @Transactional
    public ExamDto create(UUID userId, ExamInput in, String verificationStatus, boolean sample) {
        validate(userId, in);
        UUID profileId = profiles.requireActive(userId).id();
        UUID id = repo.insert(userId, profileId, in, verificationStatus, sample);
        repo.replacePortions(id, nullSafe(in.unitIds()), nullSafe(in.topicIds()));
        return get(userId, id);
    }

    @Transactional
    public ExamDto update(UUID userId, UUID id, int version, ExamInput in) {
        ExamRow before = require(userId, id);
        validate(userId, in);
        ExamDtos.Portions oldPortions = repo.portions(id);
        if (repo.update(userId, id, version, in) == 0) {
            throw ConflictException.versionMismatch();
        }
        repo.replacePortions(id, nullSafe(in.unitIds()), nullSafe(in.topicIds()));
        boolean dateChanged = !before.examDate().equals(in.examDate());
        boolean portionsChanged = !new HashSet<>(oldPortions.unitIds()).equals(new HashSet<>(nullSafe(in.unitIds())))
                || !new HashSet<>(oldPortions.topicIds()).equals(new HashSet<>(nullSafe(in.topicIds())));
        if (dateChanged || portionsChanged) {
            events.publishEvent(new ExamChangedEvent(userId, id, dateChanged, portionsChanged));
        }
        return get(userId, id);
    }

    @Transactional
    public ExamDto setStatus(UUID userId, UUID id, String status) {
        require(userId, id);
        if (!status.matches("UPCOMING|DONE|CANCELLED")) {
            throw ValidationException.forField("status", "Unknown status.");
        }
        repo.setStatus(userId, id, status);
        return get(userId, id);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        if (repo.delete(userId, id) == 0) {
            throw new NotFoundException("The exam");
        }
    }

    private void validate(UUID userId, ExamInput in) {
        access.readableBySubject(userId, in.subjectId());
        if (in.sourceDocumentId() != null && !repo.documentOwnedBy(userId, in.sourceDocumentId())) {
            throw ValidationException.forField("sourceDocumentId", "Choose one of your own documents.");
        }
        var units = new HashSet<>(repo.unitIdsOfSubject(in.subjectId()));
        var topics = new HashSet<>(repo.topicIdsOfSubject(in.subjectId()));
        if (!units.containsAll(nullSafe(in.unitIds())) || !topics.containsAll(nullSafe(in.topicIds()))) {
            throw ValidationException.forField("unitIds", "Portions must be units or topics of the chosen subject.");
        }
        if (in.pattern() != null && in.totalMarks() != null) {
            BigDecimal sum = in.pattern().stream()
                    .map(s -> s.marksEach().multiply(BigDecimal.valueOf(s.attemptAny() != null ? s.attemptAny() : s.questionCount())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (!in.pattern().isEmpty() && sum.compareTo(BigDecimal.valueOf(in.totalMarks())) != 0) {
                throw ValidationException.forField("pattern",
                        "The sections add up to " + sum.stripTrailingZeros().toPlainString() + " marks, but the total is "
                                + in.totalMarks() + ".");
            }
        }
        if (in.pattern() != null) {
            for (ExamDtos.PatternSection s : in.pattern()) {
                if (s.attemptAny() != null && s.attemptAny() > s.questionCount()) {
                    throw ValidationException.forField("pattern", "In " + s.name() + ", you cannot answer more questions than there are.");
                }
            }
        }
    }

    private ExamDto toDto(ExamRow e, LocalDate today) {
        return new ExamDto(e.id(), e.name(), e.examKind(), e.subjectId(), e.subjectName(), e.examDate(), e.startTime(),
                e.durationMinutes(), e.totalMarks(), e.pattern(), repo.portions(e.id()), e.verificationStatus(), e.status(),
                ChronoUnit.DAYS.between(today, e.examDate()), e.sample(), e.sourceDocumentId(), e.version(), e.updatedAt());
    }

    private static List<UUID> nullSafe(List<UUID> ids) {
        return ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
    }
}
