package com.smartstudy.skills;

import com.smartstudy.common.exception.ComingLaterException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.graph.Dag;
import com.smartstudy.skills.SkillDtos.ConceptInput;
import com.smartstudy.skills.SkillDtos.GoalConcept;
import com.smartstudy.skills.SkillDtos.GoalDto;
import com.smartstudy.skills.SkillDtos.GoalInput;
import com.smartstudy.skills.SkillDtos.GoalSaved;
import com.smartstudy.skills.SkillDtos.TrackDetail;
import com.smartstudy.skills.SkillDtos.TrackSummary;
import com.smartstudy.skills.SkillRepository.GoalRow;
import com.smartstudy.user.service.UserCalendar;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Skill tracks, goals and the manual roadmap builder. Skill records are kept apart from academic records. */
@Service
public class SkillService {

    static final int MAX_GOAL_CONCEPTS = 60;
    static final int MAX_ACTIVE_GOALS = 20;

    private final SkillRepository skills;
    private final SkillRoadmapService roadmaps;
    private final UserCalendar calendar;
    private final org.springframework.context.ApplicationEventPublisher events;

    public SkillService(SkillRepository skills, SkillRoadmapService roadmaps, UserCalendar calendar,
                        org.springframework.context.ApplicationEventPublisher events) {
        this.events = events;
        this.skills = skills;
        this.roadmaps = roadmaps;
        this.calendar = calendar;
    }

    // ------------------------------------------------------------------ tracks

    public List<TrackSummary> tracks(UUID userId, String category, String q) {
        return skills.tracks(userId, blank(category), blank(q));
    }

    public TrackDetail track(UUID userId, UUID id) {
        TrackSummary t = skills.track(userId, id).orElseThrow(() -> new NotFoundException("The skill track"));
        return new TrackDetail(t, skills.trackConcepts(id), skills.templates(id));
    }

    // ------------------------------------------------------------------ goals

    public List<GoalDto> goals(UUID userId, String status) {
        return skills.goals(userId, blank(status)).stream().map(g -> dto(userId, g)).toList();
    }

    public GoalDto goal(UUID userId, UUID id) {
        return dto(userId, roadmaps.requireGoal(userId, id));
    }

    @Transactional
    public GoalDto create(UUID userId, GoalInput in) {
        validate(userId, in);
        if (skills.goals(userId, "ACTIVE").size() >= MAX_ACTIVE_GOALS) {
            throw new ValidationException("You already have " + MAX_ACTIVE_GOALS + " active goals. Pause or finish one first.");
        }
        return goal(userId, skills.insertGoal(userId, in));
    }

    /** Editing weekly time or the target date reschedules the roadmap, and the reason is returned. */
    @Transactional
    public GoalSaved update(UUID userId, UUID id, GoalInput in) {
        GoalRow before = roadmaps.requireGoal(userId, id);
        validate(userId, in);
        String status = in.status() == null ? before.status() : in.status();
        skills.updateGoal(userId, id, in, status);
        if ("COMPLETED".equals(status) && !"COMPLETED".equals(before.status())) {
            events.publishEvent(new com.smartstudy.motivation.LearningActionEvent(userId, "GOAL_COMPLETED", "SKILL", id, null, null));
        }
        String note = null;
        if ("ACTIVE".equals(status)) {
            if (before.weeklyMinutes() != in.weeklyMinutes()) {
                note = roadmaps.rescheduleIfActive(userId, id, "AVAILABILITY_CHANGED",
                        "Your weekly time changed from " + before.weeklyMinutes() + " to " + in.weeklyMinutes() + " minutes");
            } else if (!Objects.equals(before.targetDate(), in.targetDate())) {
                note = roadmaps.rescheduleIfActive(userId, id, "STUDENT_REQUEST", "Your target date changed");
            }
        }
        return new GoalSaved(goal(userId, id), note);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        roadmaps.requireGoal(userId, id);
        skills.deleteGoal(userId, id);
    }

    /** The optional placement check needs the practice engine (a later phase). */
    public void placement(UUID userId, UUID id) {
        roadmaps.requireGoal(userId, id);
        throw new ComingLaterException("Coming later: the placement check is not built yet. Skip it for now; you can mark topics you already know as done on your roadmap.");
    }

    private void validate(UUID userId, GoalInput in) {
        if (in.targetDate() != null && !in.targetDate().isAfter(calendar.today(userId))) {
            throw ValidationException.forField("targetDate", "Choose a target date after today.");
        }
        if (in.skillTrackId() != null && skills.track(userId, in.skillTrackId()).isEmpty()) {
            throw ValidationException.forField("skillTrackId", "That skill track wasn't found.");
        }
    }

    private GoalDto dto(UUID userId, GoalRow g) {
        int[] p = roadmaps.progress(userId, g.id());
        return new GoalDto(g.id(), g.title(), g.motivation(), g.desiredOutcome(), g.currentLevel(), g.weeklyMinutes(), g.targetDate(),
                g.skillTrackId(), g.skillTrackTitle(), g.status(), g.projectedCompletionDate(), g.projectionReason(), p != null,
                p == null ? 0 : p[0], p == null ? 0 : p[1], g.createdAt());
    }

    // ------------------------------------------------------------------ manual builder

    public List<GoalConcept> concepts(UUID userId, UUID goalId) {
        roadmaps.requireGoal(userId, goalId);
        return skills.goalConcepts(userId, goalId);
    }

    @Transactional
    public List<GoalConcept> addConcept(UUID userId, UUID goalId, ConceptInput in) {
        roadmaps.requireGoal(userId, goalId);
        List<GoalConcept> existing = skills.goalConcepts(userId, goalId);
        if (existing.size() >= MAX_GOAL_CONCEPTS) {
            throw new ValidationException("A roadmap can hold up to " + MAX_GOAL_CONCEPTS + " topics.");
        }
        List<UUID> pre = checkPrerequisites(existing, null, in.prerequisiteIds());
        UUID id = skills.insertGoalConcept(userId, goalId, in);
        skills.replacePrerequisites(userId, id, pre);
        return skills.goalConcepts(userId, goalId);
    }

    @Transactional
    public List<GoalConcept> updateConcept(UUID userId, UUID goalId, UUID conceptId, ConceptInput in) {
        roadmaps.requireGoal(userId, goalId);
        List<GoalConcept> existing = skills.goalConcepts(userId, goalId);
        if (existing.stream().noneMatch(c -> c.id().equals(conceptId))) {
            throw new NotFoundException("The topic");
        }
        List<UUID> pre = checkPrerequisites(existing, conceptId, in.prerequisiteIds());
        skills.updateGoalConcept(userId, goalId, conceptId, in);
        skills.replacePrerequisites(userId, conceptId, pre);
        return skills.goalConcepts(userId, goalId);
    }

    @Transactional
    public List<GoalConcept> deleteConcept(UUID userId, UUID goalId, UUID conceptId) {
        roadmaps.requireGoal(userId, goalId);
        if (skills.deleteGoalConcept(userId, goalId, conceptId) == 0) {
            throw new NotFoundException("The topic");
        }
        return skills.goalConcepts(userId, goalId);
    }

    @Transactional
    public List<GoalConcept> reorder(UUID userId, UUID goalId, List<UUID> ids) {
        roadmaps.requireGoal(userId, goalId);
        Set<UUID> current = new HashSet<>(skills.goalConcepts(userId, goalId).stream().map(GoalConcept::id).toList());
        if (ids.size() != current.size() || !current.equals(new HashSet<>(ids))) {
            throw ValidationException.forField("conceptIds", "Send every topic of this roadmap exactly once.");
        }
        skills.setOrder(userId, goalId, ids);
        return skills.goalConcepts(userId, goalId);
    }

    /** Prerequisites must be other topics of the same goal, and must not create a loop. */
    static List<UUID> checkPrerequisites(List<GoalConcept> existing, UUID conceptId, List<UUID> requested) {
        List<UUID> pre = requested == null ? List.of() : requested.stream().distinct().toList();
        Set<UUID> ids = new HashSet<>(existing.stream().map(GoalConcept::id).toList());
        for (UUID p : pre) {
            if (!ids.contains(p) || p.equals(conceptId)) {
                throw ValidationException.forField("prerequisiteIds", "Choose prerequisites from the other topics of this roadmap.");
            }
        }
        if (conceptId == null) {
            return pre;   // a brand-new topic has nothing depending on it yet, so it cannot close a loop
        }
        List<Dag.Edge<UUID>> edges = new ArrayList<>();
        for (GoalConcept c : existing) {
            if (!c.id().equals(conceptId)) {
                c.prerequisiteIds().forEach(p -> edges.add(new Dag.Edge<>(c.id(), p)));
            }
        }
        pre.forEach(p -> edges.add(new Dag.Edge<>(conceptId, p)));
        Dag.findCycle(ids, edges).ifPresent(cycle -> {
            throw ValidationException.forField("prerequisiteIds",
                    "That would make a loop: topics can't depend on each other in a circle.");
        });
        return pre;
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
