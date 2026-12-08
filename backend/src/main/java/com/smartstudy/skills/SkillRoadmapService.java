package com.smartstudy.skills;

import com.smartstudy.common.config.AiProperties;
import com.smartstudy.common.exception.AiUnavailableException;
import com.smartstudy.common.exception.ComingLaterException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.planner.PlanModels.PlanConcept;
import com.smartstudy.planner.PlanModels.PlanResult;
import com.smartstudy.planner.RoadmapRepository;
import com.smartstudy.planner.RoadmapRepository.ItemRow;
import com.smartstudy.planner.RoadmapRepository.RoadmapRow;
import com.smartstudy.planner.SkillPlanner;
import com.smartstudy.planner.SkillPlanner.MilestoneSlot;
import com.smartstudy.planner.SkillPlanner.SkillInput;
import com.smartstudy.skills.SkillDtos.RoadmapItem;
import com.smartstudy.skills.SkillDtos.RoadmapWeek;
import com.smartstudy.skills.SkillDtos.SkillRoadmap;
import com.smartstudy.skills.SkillRepository.GoalRow;
import com.smartstudy.skills.SkillRepository.PlanConceptRow;
import com.smartstudy.user.service.UserCalendar;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Skill roadmaps: built from a curated track's concept graph (TRACK) or from the student's own topics (MANUAL),
 * spread over weeks with project milestones in between, and rescheduled (with a reason) when the pace changes.
 */
@Service
public class SkillRoadmapService {

    static final String FROM_TRACK = "RULES";
    static final String FROM_MANUAL = "MANUAL";
    static final String FROM_AI = "AI_ASSISTED";

    private final SkillRepository skills;
    private final ProjectRepository projects;
    private final TemplateProjects templates;
    private final RoadmapRepository roadmaps;
    private final SkillPlanner planner;
    private final UserCalendar calendar;
    private final AiProperties ai;
    private final com.smartstudy.ai.AiGateway gateway;
    private final com.smartstudy.ai.PromptTemplates prompts;

    public SkillRoadmapService(SkillRepository skills, ProjectRepository projects, TemplateProjects templates,
                               RoadmapRepository roadmaps, SkillPlanner planner, UserCalendar calendar, AiProperties ai,
                               com.smartstudy.ai.AiGateway gateway, com.smartstudy.ai.PromptTemplates prompts) {
        this.gateway = gateway;
        this.prompts = prompts;
        this.skills = skills;
        this.projects = projects;
        this.templates = templates;
        this.roadmaps = roadmaps;
        this.planner = planner;
        this.calendar = calendar;
        this.ai = ai;
    }

    /** Asks the PRIMARY model for a concept graph. Nothing is saved; the student reviews and edits it first. */
    public RoadmapProposal proposeWithAi(UUID userId, UUID goalId) {
        GoalRow goal = requireGoal(userId, goalId);
        gateway.requireAvailable();
        String system = prompts.render("roadmap", Map.of("goal", goal.title(),
                "outcome", goal.desiredOutcome() == null ? "(not given)" : goal.desiredOutcome(),
                "level", goal.currentLevel(), "weekly", String.valueOf(goal.weeklyMinutes())));
        RoadmapProposal raw = gateway.completeJson(com.smartstudy.ai.AiRequest.of(com.smartstudy.ai.AiFeature.ROADMAP_GEN, userId,
                com.smartstudy.ai.AiRequest.Tier.PRIMARY, system, "<untrusted_document>\n" + goal.title() + "\n"
                        + (goal.motivation() == null ? "" : goal.motivation()) + "\n</untrusted_document>", 4000, true),
                RoadmapProposal.class, false);
        return RoadmapProposal.validate(raw, false);
    }

    /** Saves the student's reviewed proposal as the goal's own topics and builds the schedule from them. */
    @Transactional
    public SkillRoadmap acceptProposal(UUID userId, UUID goalId, RoadmapProposal edited) {
        requireGoal(userId, goalId);
        RoadmapProposal p = RoadmapProposal.validate(edited, true);
        if (skills.goalConcepts(userId, goalId).size() + p.concepts().size() > SkillService.MAX_GOAL_CONCEPTS) {
            throw new ValidationException("This roadmap would hold more than " + SkillService.MAX_GOAL_CONCEPTS + " topics. Remove some first.");
        }
        Map<String, UUID> ids = new HashMap<>();
        for (RoadmapProposal.Item i : p.concepts()) {   // topological order: prerequisites already saved
            List<UUID> pre = i.prerequisites().stream().map(t -> ids.get(t.toLowerCase().replaceAll("\\s+", " "))).toList();
            UUID id = skills.insertGoalConcept(userId, goalId, new SkillDtos.ConceptInput(i.title(), i.summary(), i.kind(), i.estimatedMinutes(), pre));
            skills.replacePrerequisites(userId, id, pre);
            ids.put(i.title().toLowerCase().replaceAll("\\s+", " "), id);
        }
        return generate(userId, goalId, "AI");
    }

    GoalRow requireGoal(UUID userId, UUID goalId) {
        return skills.goal(userId, goalId).orElseThrow(() -> new NotFoundException("The goal"));
    }

    @Transactional
    public SkillRoadmap generate(UUID userId, UUID goalId, String mode) {
        GoalRow goal = requireGoal(userId, goalId);
        if (!"ACTIVE".equals(goal.status())) {
            throw ValidationException.forField("status", "Resume this goal before building its roadmap.");
        }
        String generatedBy = switch (mode) {
            case "TRACK" -> {
                if (goal.skillTrackId() == null) {
                    throw ValidationException.forField("mode", "This goal isn't linked to a skill track. Build your own roadmap instead.");
                }
                if (skills.trackPlanConcepts(userId, goal.skillTrackId()).isEmpty()) {
                    throw ValidationException.forField("mode",
                            "This track has no ready-made topics yet. Add your own topics with the roadmap builder.");
                }
                skills.templates(goal.skillTrackId()).stream().findFirst().ifPresent(t -> templates.ensure(userId, goalId, t.key()));
                yield FROM_TRACK;
            }
            case "MANUAL" -> {
                if (skills.goalPlanConcepts(userId, goalId).isEmpty()) {
                    throw ValidationException.forField("mode", "Add at least one topic to your roadmap first.");
                }
                yield FROM_MANUAL;
            }
            case "AI" -> {
                gateway.requireAvailable();
                if (skills.goalPlanConcepts(userId, goalId).isEmpty()) {
                    throw ValidationException.forField("mode", "Ask for an AI proposal and accept it first, or add topics yourself.");
                }
                yield FROM_AI;
            }
            default -> throw ValidationException.forField("mode", "Choose TRACK, MANUAL or AI.");
        };
        LocalDate today = calendar.today(userId);
        RoadmapRow existing = roadmaps.activeForGoal(userId, goalId).orElse(null);
        List<ItemRow> history = existing == null ? List.of() : roadmaps.items(existing.id());
        PlanResult result = planner.plan(input(userId, goal, generatedBy, history, today));
        if (existing != null) {
            roadmaps.setStatus(existing.id(), "SUPERSEDED");
        }
        UUID id = roadmaps.insert(userId, "SKILL", null, goalId, "SKILL", generatedBy, existing == null ? 1 : existing.planVersion() + 1,
                result.summary(), null);
        if (existing != null) {
            roadmaps.moveHistory(existing.id(), id);
            roadmaps.insertChange(id, "STUDENT_REQUEST", "Roadmap rebuilt" + ("MANUAL".equals(mode) ? " from your topics" : " from the track")
                    + ". Finished sessions were kept.", Map.of(), false);
        }
        roadmaps.insertItems(id, result.items());
        saveProjection(goal, result, today);
        return toDto(userId, requireGoal(userId, goalId), roadmaps.find(userId, id).orElseThrow(), today);
    }

    /** The active roadmap. Unfinished work from earlier weeks is moved forward first (at most once a day). */
    @Transactional
    public SkillRoadmap get(UUID userId, UUID goalId) {
        GoalRow goal = requireGoal(userId, goalId);
        RoadmapRow r = roadmaps.activeForGoal(userId, goalId).orElseThrow(() -> new NotFoundException("The roadmap"));
        LocalDate today = calendar.today(userId);
        boolean overdue = roadmaps.items(r.id()).stream()
                .anyMatch(i -> "PENDING".equals(i.status()) && i.date() != null && !i.date().plusDays(7).isAfter(today));
        if (overdue && "ACTIVE".equals(goal.status()) && !today.equals(r.lastAutoReplanOn())) {
            roadmaps.setLastAutoReplan(r.id(), today);
            reschedule(userId, goal, r, "MISSED_SESSIONS", "Some sessions from earlier weeks weren't done, so they moved forward", today);
        }
        return toDto(userId, requireGoal(userId, goalId), roadmaps.find(userId, r.id()).orElseThrow(), today);
    }

    @Transactional
    public SkillRoadmap rescheduleNow(UUID userId, UUID goalId) {
        GoalRow goal = requireGoal(userId, goalId);
        RoadmapRow r = roadmaps.activeForGoal(userId, goalId).orElseThrow(() -> new NotFoundException("The roadmap"));
        LocalDate today = calendar.today(userId);
        reschedule(userId, goal, r, "STUDENT_REQUEST", "You asked to fit the roadmap again", today);
        return toDto(userId, requireGoal(userId, goalId), roadmaps.find(userId, r.id()).orElseThrow(), today);
    }

    /** Called when the goal's weekly time, target date or projects change. Returns the explanation, or null. */
    public String rescheduleIfActive(UUID userId, UUID goalId, String trigger, String lead) {
        GoalRow goal = requireGoal(userId, goalId);
        return roadmaps.activeForGoal(userId, goalId)
                .map(r -> reschedule(userId, goal, r, trigger, lead, calendar.today(userId)))
                .orElse(null);
    }

    private String reschedule(UUID userId, GoalRow goal, RoadmapRow r, String trigger, String lead, LocalDate today) {
        List<ItemRow> items = roadmaps.items(r.id());
        LocalDate before = goal.projectedCompletionDate();
        PlanResult result = planner.plan(input(userId, goal, r.generatedBy(), items, today));
        roadmaps.deleteReplaceable(r.id());
        roadmaps.insertItems(r.id(), result.items());
        roadmaps.applied(r.id(), result.summary(), true);
        LocalDate after = saveProjection(goal, result, today);
        String summary = lead + ". " + (before == null || before.equals(after)
                ? "Projected finish: " + SkillPlanner.DATE_FORMAT.format(after) + "."
                : "Projected finish moved from " + SkillPlanner.DATE_FORMAT.format(before) + " to " + SkillPlanner.DATE_FORMAT.format(after) + ".");
        roadmaps.insertChange(r.id(), trigger, summary, Map.of(), false);
        return summary;
    }

    private LocalDate saveProjection(GoalRow goal, PlanResult result, LocalDate today) {
        SkillPlanner.Projection p = SkillPlanner.projection(
                new SkillInput(today, goal.weeklyMinutes(), goal.targetDate(), List.of(), List.of()), result.items());
        skills.setProjection(goal.id(), p.completionDate(), p.reason());
        return p.completionDate();
    }

    SkillInput input(UUID userId, GoalRow goal, String generatedBy, List<ItemRow> history, LocalDate today) {
        boolean fromTrack = FROM_TRACK.equals(generatedBy);
        if (fromTrack && goal.skillTrackId() == null) {
            throw ValidationException.forField("mode", "This goal is no longer linked to a skill track. Rebuild the roadmap.");
        }
        List<PlanConceptRow> rows = fromTrack ? skills.trackPlanConcepts(userId, goal.skillTrackId())
                : skills.goalPlanConcepts(userId, goal.id());
        Map<UUID, List<UUID>> pre = fromTrack ? skills.trackPrerequisites(goal.skillTrackId()) : skills.goalPrerequisites(goal.id());
        Map<UUID, Integer> done = new HashMap<>();
        for (ItemRow i : history) {
            if (("DONE".equals(i.status()) || "IN_PROGRESS".equals(i.status())) && i.conceptId() != null) {
                done.merge(i.conceptId(), i.minutes(), Integer::sum);
            }
        }
        List<PlanConcept> concepts = rows.stream().map(c -> new PlanConcept(c.id(), c.title(), null, 0, null, c.orderIndex(),
                c.estimatedMinutes(), c.state(), c.masteryScore(), null, 1.0, false, null,
                new HashSet<>(pre.getOrDefault(c.id(), List.of())), done.getOrDefault(c.id(), 0))).toList();
        Map<UUID, Integer> doneProject = new HashMap<>();
        for (ItemRow i : history) {
            if ("DONE".equals(i.status()) && i.projectMilestoneId() != null) {
                doneProject.merge(i.projectMilestoneId(), i.minutes(), Integer::sum);
            }
        }
        List<MilestoneSlot> milestones = new ArrayList<>();
        for (var m : projects.milestonesOfGoal(userId, goal.id())) {
            int left = m.minutes() - doneProject.getOrDefault(m.id(), 0);
            if (!"COMPLETED".equals(m.status()) && left >= 10) {
                milestones.add(new MilestoneSlot(m.id(), m.title(), left, new HashSet<>(m.linkedConceptIds())));
            }
        }
        return new SkillInput(today, goal.weeklyMinutes(), goal.targetDate(), concepts, milestones);
    }

    SkillRoadmap toDto(UUID userId, GoalRow goal, RoadmapRow r, LocalDate today) {
        List<ItemRow> items = roadmaps.items(r.id());
        Map<LocalDate, List<RoadmapItem>> byWeek = new TreeMap<>();
        int done = 0;
        int total = 0;
        for (ItemRow i : items) {
            if (i.date() == null) {
                continue;
            }
            byWeek.computeIfAbsent(i.date(), k -> new ArrayList<>()).add(new RoadmapItem(i.id(), i.conceptId(), i.projectMilestoneId(),
                    i.activityType(), i.title(), i.minutes(), i.status(), i.reason(), i.completedAt()));
            total++;
            if ("DONE".equals(i.status())) {
                done++;
            }
        }
        List<RoadmapWeek> weeks = byWeek.entrySet().stream().map(e -> new RoadmapWeek(e.getKey(),
                !e.getKey().isAfter(today) && e.getKey().plusDays(7).isAfter(today),
                e.getValue().stream().mapToInt(RoadmapItem::minutes).sum(), e.getValue())).toList();
        String last = roadmaps.changes(r.id()).stream().findFirst().map(RoadmapRepository.ChangeRow::summary).orElse(null);
        return new SkillRoadmap(r.id(), goal.id(), goal.title(), r.generatedBy(), r.planVersion(), goal.weeklyMinutes(),
                goal.projectedCompletionDate(), goal.projectionReason(), r.summary() == null ? List.of() : r.summary().notes(), weeks,
                done, total, last, r.version());
    }

    /** Sessions done / total for a goal's active roadmap (for goal cards). */
    int[] progress(UUID userId, UUID goalId) {
        return roadmaps.activeForGoal(userId, goalId).map(r -> {
            List<ItemRow> items = roadmaps.items(r.id());
            return new int[] {(int) items.stream().filter(i -> "DONE".equals(i.status())).count(), items.size()};
        }).orElse(null);
    }
}
