package com.smartstudy.document;

import com.smartstudy.academic.AcademicProfile;
import com.smartstudy.academic.AcademicProfileService;
import com.smartstudy.academic.CalendarRepository;
import com.smartstudy.academic.CalendarService;
import com.smartstudy.academic.CurriculumAccess;
import com.smartstudy.academic.CurriculumRepository;
import com.smartstudy.academic.ExamDtos;
import com.smartstudy.academic.ExamRepository;
import com.smartstudy.academic.ExamService;
import com.smartstudy.academic.SyllabusDtos;
import com.smartstudy.academic.SyllabusRepository;
import com.smartstudy.academic.SyllabusService;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.document.DocumentDtos.ConfirmResult;
import com.smartstudy.document.DocumentDtos.Draft;
import com.smartstudy.document.DocumentDtos.DraftExam;
import com.smartstudy.document.DocumentDtos.DraftSubject;
import com.smartstudy.document.DocumentDtos.DraftUnit;
import com.smartstudy.document.DocumentRepository.DocumentRow;
import com.smartstudy.question.QuestionImportRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes a confirmed draft as real records — subjects/units/topics, events, marks, exams and previous-year
 * questions — in ONE transaction: if anything fails, nothing is written.
 *
 * <p>Subjects, units and topics are merged by name/number, so confirming a newer version of a syllabus adds what is
 * new and never deletes topics the student already has progress on. Exams and events from a replaced document are
 * updated/replaced (exam changes then trigger a replan through {@code ExamChangedEvent}).
 */
@Service
public class DraftImporter {

    private final AcademicProfileService profiles;
    private final CurriculumAccess access;
    private final CurriculumRepository curricula;
    private final SyllabusRepository syllabus;
    private final SyllabusService syllabusService;
    private final CalendarRepository calendar;
    private final ExamService exams;
    private final ExamRepository examRepo;
    private final QuestionImportRepository questions;
    private final DocumentRepository documents;

    public DraftImporter(AcademicProfileService profiles, CurriculumAccess access, CurriculumRepository curricula,
                         SyllabusRepository syllabus, SyllabusService syllabusService, CalendarRepository calendar,
                         ExamService exams, ExamRepository examRepo, QuestionImportRepository questions,
                         DocumentRepository documents) {
        this.profiles = profiles;
        this.access = access;
        this.curricula = curricula;
        this.syllabus = syllabus;
        this.syllabusService = syllabusService;
        this.calendar = calendar;
        this.exams = exams;
        this.examRepo = examRepo;
        this.questions = questions;
        this.documents = documents;
    }

    @Transactional
    public ConfirmResult importDraft(UUID userId, DocumentRow doc, Draft draft) {
        if (draft == null || draft.isEmpty()) {
            throw new ValidationException("Add at least one item before confirming, or reject this extraction.");
        }
        AcademicProfile profile = profiles.requireActive(userId);
        int[] c = new int[8];   // subjects, units, topics, events, marks, exams, examsUpdated, questions

        Map<String, UUID> subjectIds = new HashMap<>();
        syllabusService.mySubjects(userId).forEach(s -> {
            subjectIds.putIfAbsent(key(s.name()), s.id());
            if (s.code() != null) {
                subjectIds.putIfAbsent(key(s.code()), s.id());
            }
        });

        if (!draft.subjectsOrEmpty().isEmpty()) {
            UUID curriculumId = targetCurriculum(userId, doc);
            Map<String, UUID> inCurriculum = new HashMap<>();
            syllabus.subjects(userId, List.of(curriculumId)).forEach(s -> inCurriculum.put(key(s.name()), s.id()));
            for (DraftSubject s : draft.subjectsOrEmpty()) {
                UUID sid = inCurriculum.get(key(s.name()));
                if (sid == null) {
                    String category = s.category() == null ? "GENERAL" : s.category();
                    sid = syllabus.insertSubject(curriculumId,
                            new SyllabusDtos.SubjectInput(s.code(), s.name(), s.credits(), category, null),
                            category, SyllabusDtos.defaultMapMode(category));
                    inCurriculum.put(key(s.name()), sid);
                    c[0]++;
                }
                subjectIds.put(key(s.name()), sid);
                if (s.code() != null && !s.code().isBlank()) {
                    subjectIds.put(key(s.code()), sid);
                }
                mergeUnits(userId, sid, s.units() == null ? List.of() : s.units(), c);
            }
            curricula.touch(curriculumId);
            documents.setCurriculum(userId, doc.id(), curriculumId);
        }

        if (doc.supersedesDocumentId() != null && !draft.eventsOrEmpty().isEmpty()) {
            calendar.deleteEventsFromDocument(userId, doc.supersedesDocumentId());
        }
        for (int i = 0; i < draft.eventsOrEmpty().size(); i++) {
            var e = draft.eventsOrEmpty().get(i);
            if (e.endDate() != null && e.endDate().isBefore(e.startDate())) {
                throw ValidationException.forField("events[" + i + "].endDate", "The end date must be on or after the start date.");
            }
            UUID subjectId = e.subjectName() == null || e.subjectName().isBlank() ? null
                    : subject(subjectIds, e.subjectName(), "events[" + i + "].subjectName");
            calendar.insertEvent(userId, profile.id(),
                    new ExamDtos.EventInput(e.eventType(), e.title(), e.startDate(), e.endDate(), subjectId, null), doc.id(), false);
            c[3]++;
        }

        for (int i = 0; i < draft.marksOrEmpty().size(); i++) {
            var m = draft.marksOrEmpty().get(i);
            UUID subjectId = subject(subjectIds, m.subjectName(), "marks[" + i + "].subjectName");
            try {
                CalendarService.validateMarks(m.components());
            } catch (ValidationException ex) {
                throw ValidationException.forField("marks[" + i + "].components", ex.getMessage());
            }
            calendar.replaceMarks(userId, subjectId, m.components(), doc.id(), false);
            c[4]++;
        }

        for (int i = 0; i < draft.examsOrEmpty().size(); i++) {
            DraftExam e = draft.examsOrEmpty().get(i);
            String field = "exams[" + i + "]";
            UUID subjectId = subject(subjectIds, e.subjectName(), field + ".subjectName");
            List<UUID> unitIds = new ArrayList<>();
            for (Integer n : e.unitNumbers() == null ? List.<Integer>of() : e.unitNumbers()) {
                unitIds.add(unitByNumber(subjectId, n, field + ".unitNumbers"));
            }
            var input = new ExamDtos.ExamInput(e.name(), e.examKind(), subjectId, e.examDate(), e.startTime(), e.durationMinutes(),
                    e.totalMarks(), e.pattern(), unitIds, List.of(), doc.id());
            var previous = doc.supersedesDocumentId() == null ? null
                    : examRepo.findFromDocument(userId, doc.supersedesDocumentId(), subjectId, e.name()).orElse(null);
            try {
                if (previous != null) {
                    exams.update(userId, previous.id(), previous.version(), input);
                    c[6]++;
                } else {
                    exams.create(userId, input, "STUDENT_UPLOADED", false);
                    c[5]++;
                }
            } catch (ValidationException ex) {
                String f = ex.getFieldErrors().isEmpty() ? "" : "." + ex.getFieldErrors().get(0).field();
                throw ValidationException.forField(field + f, ex.getMessage());
            }
        }

        for (int i = 0; i < draft.questionsOrEmpty().size(); i++) {
            var q = draft.questionsOrEmpty().get(i);
            UUID subjectId = subject(subjectIds, q.subjectName(), "questions[" + i + "].subjectName");
            UUID unitId = q.unitNumber() == null ? null : unitByNumber(subjectId, q.unitNumber(), "questions[" + i + "].unitNumber");
            questions.insertPreviousYear(userId, subjectId, unitId, doc.id(), q.questionType(), q.stem(), q.marks(), q.examYear(),
                    q.examSession(), false);
            c[7]++;
        }
        return new ConfirmResult(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7]);
    }

    /** The document's own curriculum when it can still be edited, otherwise the student's private one. */
    private UUID targetCurriculum(UUID userId, DocumentRow doc) {
        if (doc.curriculumId() != null) {
            var existing = curricula.findById(doc.curriculumId());
            if (existing.isPresent() && existing.get().ownedBy(userId) && "PRIVATE".equals(existing.get().visibility())) {
                return existing.get().id();
            }
        }
        UUID id = profiles.ownCurriculumFor(userId, doc.id());
        access.editable(userId, id);
        return id;
    }

    private void mergeUnits(UUID userId, UUID subjectId, List<DraftUnit> units, int[] c) {
        List<Map<String, Object>> rows = syllabus.unitRows(subjectId);
        for (DraftUnit u : units) {
            UUID unitId = rows.stream()
                    .filter(r -> u.number() != null ? u.number().equals(((Number) r.get("number")).intValue())
                            : key(u.title()).equals(key((String) r.get("title"))))
                    .map(r -> (UUID) r.get("id")).findFirst().orElse(null);
            if (unitId == null) {
                unitId = syllabus.insertUnit(subjectId, u.number(), u.title());
                rows = syllabus.unitRows(subjectId);
                c[1]++;
            }
            final UUID uid = unitId;
            var existingTopics = syllabus.topics(userId, subjectId).stream()
                    .filter(t -> t.unitId().equals(uid)).map(t -> key(t.title())).toList();
            List<String> added = new ArrayList<>();
            for (String t : u.topics() == null ? List.<String>of() : u.topics()) {
                if (!existingTopics.contains(key(t)) && !added.contains(key(t))) {
                    syllabus.insertTopic(unitId, userId, new SyllabusDtos.TopicInput(t, null, null, null, null));
                    added.add(key(t));
                    c[2]++;
                }
            }
        }
    }

    private UUID unitByNumber(UUID subjectId, int number, String field) {
        return syllabus.unitRows(subjectId).stream()
                .filter(r -> ((Number) r.get("number")).intValue() == number)
                .map(r -> (UUID) r.get("id")).findFirst()
                .orElseThrow(() -> ValidationException.forField(field, "This subject has no unit " + number + "."));
    }

    private static UUID subject(Map<String, UUID> ids, String name, String field) {
        UUID id = ids.get(key(name));
        if (id == null) {
            throw ValidationException.forField(field, "There is no subject called \"" + name.trim()
                    + "\" in your syllabus. Add it first, or fix the name.");
        }
        return id;
    }

    private static String key(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
