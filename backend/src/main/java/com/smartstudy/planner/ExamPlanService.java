package com.smartstudy.planner;

import com.smartstudy.academic.ExamChangedEvent;
import com.smartstudy.academic.ExamDtos.Portions;
import com.smartstudy.academic.ExamRepository;
import com.smartstudy.academic.ExamRepository.ExamRow;
import com.smartstudy.academic.ExamService;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.planner.PlanDtos.ChangeDto;
import com.smartstudy.planner.PlanDtos.DayDto;
import com.smartstudy.planner.PlanDtos.ItemDto;
import com.smartstudy.planner.PlanDtos.ItemResult;
import com.smartstudy.planner.PlanDtos.PlanDto;
import com.smartstudy.planner.PlanDtos.ReadinessDto;
import com.smartstudy.planner.PlanDtos.TopicReadiness;
import com.smartstudy.planner.PlanModels.PlanConcept;
import com.smartstudy.planner.PlanModels.PlanInput;
import com.smartstudy.planner.PlanModels.PlanResult;
import com.smartstudy.planner.PlanModels.PlanSummary;
import com.smartstudy.planner.PlanModels.PlannedItem;
import com.smartstudy.planner.RoadmapRepository.ChangeRow;
import com.smartstudy.planner.RoadmapRepository.ItemRow;
import com.smartstudy.planner.RoadmapRepository.RoadmapRow;
import com.smartstudy.user.model.UserPreferences;
import com.smartstudy.user.service.StudyTimeChangedEvent;
import com.smartstudy.user.service.UserCalendar;
import com.smartstudy.user.service.UserService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/** Exam plans: generate, show, replan (with stability rules and explanations), accept/keep changes, readiness. */
@Service
public class ExamPlanService {

    static final Set<String> LIMITED_TRIGGERS = Set.of("MISSED_SESSIONS", "TOOK_LONGER", "LEARNED_FASTER");
    static final Set<String> STRONG_STATES = Set.of("DEMONSTRATED_UNDERSTANDING", "MASTERED");

    private final RoadmapRepository roadmaps;
    private final PlannerInputsRepository inputs;
    private final ExamService exams;
    private final ExamRepository examRepo;
    private final UserService users;
    private final UserCalendar calendar;
    private final ExamPlanner planner;
    private final JsonMapper mapper;
    private final int sprintThresholdDays;
    private org.springframework.context.ApplicationEventPublisher events;

    @org.springframework.beans.factory.annotation.Autowired
    void setEvents(org.springframework.context.ApplicationEventPublisher events) {
        this.events = events;
    }

    public ExamPlanService(RoadmapRepository roadmaps, PlannerInputsRepository inputs, ExamService exams, ExamRepository examRepo,
                           UserService users, UserCalendar calendar, ExamPlanner planner, JsonMapper mapper,
                           @Value("${planner.sprint-threshold-days:5}") int sprintThresholdDays) {
        this.roadmaps = roadmaps;
        this.inputs = inputs;
        this.exams = exams;
        this.examRepo = examRepo;
        this.users = users;
        this.calendar = calendar;
        this.planner = planner;
        this.mapper = mapper;
        this.sprintThresholdDays = sprintThresholdDays;
    }

    // ------------------------------------------------------------------ generate / show

    @Transactional
    public PlanDto generate(UUID userId, UUID examId, PlanDtos.GenerateInput in) {
        ExamRow exam = exams.require(userId, examId);
        LocalDate today = calendar.today(userId);
        requireUpcoming(exam, today);
        RoadmapRow existing = roadmaps.activeForExam(userId, examId).orElse(null);
        String mode = in != null && in.mode() != null ? in.mode()
                : existing != null ? existing.mode() : ExamPlanner.suggestMode(ChronoUnit.DAYS.between(today, exam.examDate()), sprintThresholdDays);
        Map<DayOfWeek, Integer> overrides = in != null && in.minutesOverrides() != null ? in.minutesOverrides()
                : existing != null ? existing.minutesOverrides() : null;
        List<ItemRow> history = existing == null ? List.of() : roadmaps.items(existing.id());
        PlanInput input = buildInput(userId, exam, mode, overrides, history, today);
        PlanResult result = planner.plan(input);

        if (existing != null) {
            roadmaps.setStatus(existing.id(), "SUPERSEDED");
            roadmaps.closePending(existing.id());
        }
        UUID id = roadmaps.insert(userId, "ACADEMIC", examId, null, mode, "RULES", existing == null ? 1 : existing.planVersion() + 1,
                result.summary(), overrides);
        if (existing != null) {
            roadmaps.moveHistory(existing.id(), id);
            roadmaps.insertChange(id, "STUDENT_REQUEST", "New plan in " + modeLabel(mode) + " mode. Finished sessions were kept.",
                    Map.of(), false);
        }
        roadmaps.insertItems(id, result.items());
        return toDto(userId, exam, roadmaps.find(userId, id).orElseThrow(), today);
    }

    /** The active plan. Opening it also checks for sessions missed on earlier days (and replans if needed). */
    @Transactional
    public PlanDto get(UUID userId, UUID examId) {
        ExamRow exam = exams.require(userId, examId);
        RoadmapRow r = roadmaps.activeForExam(userId, examId).orElseThrow(() -> new NotFoundException("The plan"));
        LocalDate today = calendar.today(userId);
        replanRoadmap(userId, exam, r, "MISSED_SESSIONS", null, today);
        return toDto(userId, exam, roadmaps.find(userId, r.id()).orElseThrow(), today);
    }

    // ------------------------------------------------------------------ replanning

    @Transactional
    public ChangeDto replan(UUID userId, UUID examId) {
        ExamRow exam = exams.require(userId, examId);
        RoadmapRow r = roadmaps.activeForExam(userId, examId).orElseThrow(() -> new NotFoundException("The plan"));
        LocalDate today = calendar.today(userId);
        requireUpcoming(exam, today);
        ChangeRow c = replanRoadmap(userId, exam, r, "STUDENT_REQUEST", "You asked for a fresh plan", today);
        return c == null ? null : changeDto(c);
    }

    /**
     * The core of adaptive replanning. Only future, unfinished sessions are touched; finished ones stay as history.
     * Returns the recorded change, or null when nothing needed to change.
     */
    ChangeRow replanRoadmap(UUID userId, ExamRow exam, RoadmapRow r, String trigger, String lead, LocalDate today) {
        List<String> missed = roadmaps.markMissed(r.id(), today);
        if (!exam.examDate().isAfter(today)) {
            return null;
        }
        if ("MISSED_SESSIONS".equals(trigger)) {
            if (missed.isEmpty()) {
                return null;
            }
            lead = "You missed " + missed.size() + (missed.size() == 1 ? " session" : " sessions") + " ("
                    + String.join(", ", missed.subList(0, Math.min(3, missed.size()))) + (missed.size() > 3 ? ", …" : "")
                    + "), so the plan was adjusted";
        }
        if (LIMITED_TRIGGERS.contains(trigger) && today.equals(r.lastAutoReplanOn())) {
            return null;   // at most one automatic replan per day
        }
        List<ItemRow> items = roadmaps.items(r.id());
        PlanResult result = planner.plan(buildInput(userId, exam, r.mode(), r.minutesOverrides(), items, today));
        List<ItemRow> future = items.stream().filter(ItemRow::replaceable).toList();
        PlanDiff.Result diff = PlanDiff.compare(future, result.items());
        if (LIMITED_TRIGGERS.contains(trigger)) {
            roadmaps.setLastAutoReplan(r.id(), today);
        }
        if (diff.changed() == 0) {
            return null;
        }
        String summary = PlanDiff.explain(lead, diff);
        boolean needsChoice = !"STUDENT_REQUEST".equals(trigger) && !future.isEmpty() && diff.changed() > 0.2 * future.size();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("moved", diff.moved());
        details.put("added", diff.added());
        details.put("removed", diff.removed());
        details.put("setAside", diff.setAside());
        details.put("lines", diff.details());
        if (needsChoice) {
            roadmaps.closePending(r.id());
            details.put("baseVersion", roadmaps.find(userId, r.id()).orElseThrow().version());
            details.put("proposedItems", result.items());
            details.put("proposedSummary", result.summary());
            UUID id = roadmaps.insertChange(r.id(), trigger, summary, details, true);
            return roadmaps.changeOwnedBy(userId, id).orElseThrow();
        }
        apply(r.id(), result.items(), result.summary());
        UUID id = roadmaps.insertChange(r.id(), trigger, summary, details, false);
        return roadmaps.changeOwnedBy(userId, id).orElseThrow();
    }

    private void apply(UUID roadmapId, List<PlannedItem> items, PlanSummary summary) {
        roadmaps.deleteReplaceable(roadmapId);
        roadmaps.insertItems(roadmapId, items);
        roadmaps.applied(roadmapId, summary, true);
    }

    public List<ChangeDto> changes(UUID userId, UUID examId) {
        exams.require(userId, examId);
        RoadmapRow r = roadmaps.activeForExam(userId, examId).orElseThrow(() -> new NotFoundException("The plan"));
        return roadmaps.changes(r.id()).stream().map(ExamPlanService::changeDto).toList();
    }

    /** "Accept changes": applies the proposed plan, unless the plan changed since it was proposed. */
    @Transactional
    public PlanDto decide(UUID userId, UUID examId, UUID changeId, boolean accept) {
        ExamRow exam = exams.require(userId, examId);
        ChangeRow c = roadmaps.changeOwnedBy(userId, changeId).orElseThrow(() -> new NotFoundException("The plan change"));
        RoadmapRow r = roadmaps.find(userId, c.roadmapId()).orElseThrow();
        if (!examId.equals(r.examId())) {
            throw new NotFoundException("The plan change");
        }
        if (!c.requiresAcceptance() || c.accepted() != null) {
            throw new ConflictException("CHANGE_ALREADY_DECIDED", "This change was already decided.");
        }
        if (accept) {
            Object base = c.details().get("baseVersion");
            if (!(base instanceof Number n) || n.intValue() != r.version()) {
                throw new ConflictException("CONFLICT_VERSION", "Your plan changed after this suggestion was made. Ask for a fresh plan instead.");
            }
            List<PlannedItem> items = mapper.convertValue(c.details().get("proposedItems"),
                    mapper.getTypeFactory().constructCollectionType(List.class, PlannedItem.class));
            PlanSummary summary = mapper.convertValue(c.details().get("proposedSummary"), PlanSummary.class);
            apply(r.id(), items, summary);
        }
        roadmaps.decide(changeId, accept);
        return toDto(userId, exam, roadmaps.find(userId, r.id()).orElseThrow(), calendar.today(userId));
    }

    /** Marks a session done/skipped etc. A session that took much longer than planned triggers a replan. */
    @Transactional
    public ItemResult updateItem(UUID userId, UUID itemId, PlanDtos.ItemPatch patch) {
        ItemRow item = roadmaps.itemOwnedBy(userId, itemId).orElseThrow(() -> new NotFoundException("The session"));
        String status = patch.status() != null ? patch.status() : item.status();
        if ("MISSED".equals(item.status()) && "PENDING".equals(status)) {
            throw ValidationException.forField("status", "A missed session can be marked done or skipped, not pending.");
        }
        roadmaps.updateItem(itemId, status, patch.actualMinutes());
        if ("DONE".equals(status) && !"DONE".equals(item.status()) && events != null) {
            events.publishEvent(new com.smartstudy.motivation.LearningActionEvent(userId, "PLAN_ITEM_DONE",
                    roadmaps.find(userId, item.roadmapId()).map(r -> r.domain()).orElse(null), itemId, item.conceptId(), null));
        }
        ChangeRow change = null;
        RoadmapRow r = roadmaps.find(userId, item.roadmapId()).orElseThrow();
        if (patch.actualMinutes() != null && item.conceptId() != null && "ACADEMIC".equals(r.domain()) && "ACTIVE".equals(r.status())
                && patch.actualMinutes() > 1.5 * item.minutes()) {
            ExamRow exam = exams.require(userId, r.examId());
            change = replanRoadmap(userId, exam, r, "TOOK_LONGER", "\"" + item.title() + "\" took longer than planned ("
                    + patch.actualMinutes() + " min instead of " + item.minutes() + ")", calendar.today(userId));
        }
        ItemRow updated = roadmaps.itemOwnedBy(userId, itemId).orElseThrow();
        return new ItemResult(itemDto(updated), change == null ? null : changeDto(change));
    }

    // ------------------------------------------------------------------ events

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onExamChanged(ExamChangedEvent e) {
        roadmaps.activeForExam(e.userId(), e.examId()).ifPresent(r -> {
            ExamRow exam = exams.require(e.userId(), e.examId());
            String trigger = e.dateChanged() ? "EXAM_DATE_CHANGED" : "PORTIONS_CHANGED";
            String lead = e.dateChanged() ? "The exam date changed to " + ExamPlanner.DAY.format(exam.examDate())
                    : "The exam portions changed";
            replanRoadmap(e.userId(), exam, r, trigger, lead, calendar.today(e.userId()));
        });
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onStudyTimeChanged(StudyTimeChangedEvent e) {
        LocalDate today = calendar.today(e.userId());
        for (RoadmapRow r : roadmaps.activeAcademic(e.userId())) {
            ExamRow exam = exams.require(e.userId(), r.examId());
            replanRoadmap(e.userId(), exam, r, "AVAILABILITY_CHANGED", "Your study time changed", today);
        }
    }

    /** Daily check for missed sessions (runs hourly; each student's own "today" decides). */
    @Transactional
    public int sweepMissed(UUID userId, UUID roadmapId) {
        RoadmapRow r = roadmaps.find(userId, roadmapId).orElse(null);
        if (r == null || !"ACTIVE".equals(r.status()) || r.examId() == null) {
            return 0;
        }
        ExamRow exam = exams.require(userId, r.examId());
        return replanRoadmap(userId, exam, r, "MISSED_SESSIONS", null, calendar.today(userId)) == null ? 0 : 1;
    }

    // ------------------------------------------------------------------ readiness

    public ReadinessDto readiness(UUID userId, UUID examId) {
        ExamRow exam = exams.require(userId, examId);
        Selection sel = select(userId, exam);
        List<TopicReadiness> topics = new ArrayList<>();
        List<Readiness.Weighted> ready = new ArrayList<>();
        List<Readiness.Weighted> mastery = new ArrayList<>();
        for (PlannerInputsRepository.TopicRow t : sel.topics) {
            if (!sel.selected.contains(t.id())) {
                continue;
            }
            double w = sel.weights.getOrDefault(t.unitId(), 1.0);
            double r = Readiness.topic(t.masteryScore(), t.examStyle());
            topics.add(new TopicReadiness(t.id(), t.title(), t.unitNumber(), w, pct(t.masteryScore()), pct(r),
                    t.examStyle() == null ? null : pct(t.examStyle()), t.state()));
            ready.add(new Readiness.Weighted(w, r));
            mastery.add(new Readiness.Weighted(w, t.masteryScore()));
        }
        int readiness = pct(Readiness.weightedAverage(ready));
        int masteryPct = pct(Readiness.weightedAverage(mastery));
        roadmaps.recordReadiness(userId, examId, calendar.today(userId), readiness, masteryPct);
        return new ReadinessDto(examId, readiness, masteryPct, sel.weightsAssumed, Readiness.NOTE, topics);
    }

    // ------------------------------------------------------------------ inputs

    private record Selection(List<PlannerInputsRepository.TopicRow> topics, Set<UUID> selected, Map<UUID, Double> weights,
                             boolean weightsAssumed, boolean portionsAssumed, Map<UUID, Set<UUID>> prerequisites) {}

    private Selection select(UUID userId, ExamRow exam) {
        List<PlannerInputsRepository.TopicRow> topics = inputs.topicsOfSubject(userId, exam.subjectId());
        Portions portions = examRepo.portions(exam.id());
        boolean portionsAssumed = portions.unitIds().isEmpty() && portions.topicIds().isEmpty();
        Set<UUID> selected = new HashSet<>();
        for (var t : topics) {
            if (portionsAssumed || portions.unitIds().contains(t.unitId()) || portions.topicIds().contains(t.id())) {
                selected.add(t.id());
            }
        }
        Map<UUID, Double> pyq = inputs.pyqMarksByUnit(userId, exam.subjectId());
        double total = pyq.values().stream().mapToDouble(Double::doubleValue).sum();
        Map<UUID, Double> weights = new HashMap<>();
        if (total > 0) {
            topics.forEach(t -> weights.put(t.unitId(), 1 + 2 * pyq.getOrDefault(t.unitId(), 0.0) / total));
        }
        return new Selection(topics, selected, weights, total == 0, portionsAssumed, inputs.requiredPrerequisites(exam.subjectId()));
    }

    PlanInput buildInput(UUID userId, ExamRow exam, String mode, Map<DayOfWeek, Integer> overrides, List<ItemRow> existing,
                         LocalDate today) {
        Selection sel = select(userId, exam);
        if (sel.selected.isEmpty()) {
            throw new ValidationException("Add topics to this subject (or choose portions) before making a plan.");
        }
        Map<UUID, PlannerInputsRepository.TopicRow> byId = new LinkedHashMap<>();
        sel.topics.forEach(t -> byId.put(t.id(), t));

        // Unmastered REQUIRED prerequisites outside the portions become "foundation" items.
        Map<UUID, String> foundations = new LinkedHashMap<>();
        List<UUID> stack = new ArrayList<>(sel.selected);
        while (!stack.isEmpty()) {
            UUID cur = stack.remove(stack.size() - 1);
            for (UUID p : sel.prerequisites.getOrDefault(cur, Set.of())) {
                var row = byId.get(p);
                if (row == null || sel.selected.contains(p) || foundations.containsKey(p) || STRONG_STATES.contains(row.state())) {
                    continue;
                }
                foundations.put(p, byId.containsKey(cur) ? byId.get(cur).title() : "a later topic");
                stack.add(p);
            }
        }
        Set<UUID> planned = new HashSet<>(sel.selected);
        planned.addAll(foundations.keySet());

        // Progress counts the planned work that was done. A topic whose sessions took much longer than planned
        // (more than 1.5×) gets proportionally more remaining time, at most double.
        Map<UUID, Integer> done = new HashMap<>();
        Map<UUID, Double> slower = new HashMap<>();
        Map<LocalDate, Integer> usedToday = new HashMap<>();
        for (ItemRow i : existing) {
            if ("DONE".equals(i.status()) || "IN_PROGRESS".equals(i.status())) {
                if (i.conceptId() != null) {
                    done.merge(i.conceptId(), i.minutes(), Integer::sum);
                    if (i.actualMinutes() != null && i.actualMinutes() > 1.5 * i.minutes()) {
                        slower.merge(i.conceptId(), Math.min(2.0, i.actualMinutes() / (double) i.minutes()), Math::max);
                    }
                }
                if (today.equals(i.date())) {
                    usedToday.merge(today, i.actualMinutes() != null ? i.actualMinutes() : i.minutes(), Integer::sum);
                }
            }
        }
        List<PlanConcept> concepts = new ArrayList<>();
        for (var t : sel.topics) {
            if (!planned.contains(t.id())) {
                continue;
            }
            Set<UUID> pre = new HashSet<>(sel.prerequisites.getOrDefault(t.id(), Set.of()));
            pre.retainAll(planned);
            concepts.add(new PlanConcept(t.id(), t.title(), t.unitId(), t.unitNumber(), t.unitTitle(), t.orderIndex(),
                    (int) Math.round(t.estimatedMinutes() * slower.getOrDefault(t.id(), 1.0)
                            * com.smartstudy.mastery.AdaptationRules.paceFactor(t.pace())), t.state(), t.masteryScore(), null,
                    sel.weights.getOrDefault(t.unitId(), 1.0),
                    foundations.containsKey(t.id()), foundations.get(t.id()), pre, done.getOrDefault(t.id(), 0)));
        }
        UserPreferences prefs = users.preferences(userId);
        Map<DayOfWeek, Integer> minutes = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) {
            minutes.put(d, prefs.minutesFor(d));
        }
        if (overrides != null) {
            minutes.putAll(overrides);
        }
        return new PlanInput(today, exam.examDate(), mode, inputs.subjectCategory(exam.subjectId()), concepts, minutes,
                new HashSet<>(prefs.restDays()), exam.durationMinutes(), sel.weightsAssumed, sel.portionsAssumed, usedToday);
    }

    // ------------------------------------------------------------------ mapping

    private PlanDto toDto(UUID userId, ExamRow exam, RoadmapRow r, LocalDate today) {
        List<ItemRow> items = roadmaps.items(r.id());
        Set<LocalDate> revision = r.summary() == null ? Set.of() : new HashSet<>(r.summary().revisionDays());
        Map<LocalDate, List<ItemDto>> byDay = new java.util.TreeMap<>();
        List<ItemDto> aside = new ArrayList<>();
        for (ItemRow i : items) {
            if (i.date() == null) {
                aside.add(itemDto(i));
            } else {
                byDay.computeIfAbsent(i.date(), k -> new ArrayList<>()).add(itemDto(i));
            }
        }
        List<DayDto> days = byDay.entrySet().stream().map(e -> new DayDto(e.getKey(), e.getKey().equals(today),
                revision.contains(e.getKey()), e.getValue().stream().filter(x -> !"MISSED".equals(x.status()))
                .mapToInt(ItemDto::minutes).sum(), e.getValue())).toList();
        int done = (int) items.stream().filter(i -> "DONE".equals(i.status())).count();
        int total = (int) items.stream().filter(i -> !"DEPRIORITISED".equals(i.status())).count();
        long daysLeft = ChronoUnit.DAYS.between(today, exam.examDate());
        return new PlanDto(r.id(), exam.id(), exam.name(), exam.subjectName(), exam.examDate(), daysLeft, r.mode(),
                ExamPlanner.suggestMode(daysLeft, sprintThresholdDays), r.planVersion(), r.generatedBy(), r.summary(), days, aside,
                roadmaps.pendingChange(r.id()).map(ExamPlanService::changeDto).orElse(null), r.minutesOverrides(), done, total,
                r.version());
    }

    static ItemDto itemDto(ItemRow i) {
        return new ItemDto(i.id(), i.conceptId(), i.activityType(), i.title(), i.date(), i.minutes(), i.priority(), i.status(),
                i.foundation(), i.reason(), i.actualMinutes(), i.completedAt());
    }

    static ChangeDto changeDto(ChangeRow c) {
        return new ChangeDto(c.id(), c.trigger(), c.summary(), c.requiresAcceptance(), c.accepted(), c.createdAt(), c.decidedAt());
    }

    private static void requireUpcoming(ExamRow exam, LocalDate today) {
        if (!exam.examDate().isAfter(today)) {
            throw new ConflictException("EXAM_NOT_UPCOMING", "This exam is today or already over, so there is nothing left to plan.");
        }
    }

    private static String modeLabel(String mode) {
        return switch (mode) {
            case PlanModels.DEEP -> "Deep Learning";
            case PlanModels.SPRINT -> "Exam Sprint";
            default -> "Exam Preparation";
        };
    }

    private static int pct(double v) {
        return (int) Math.round(v * 100);
    }
}
