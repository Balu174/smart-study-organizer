package com.smartstudy.skills;

import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.planner.RoadmapRepository;
import com.smartstudy.skills.ProjectRepository.MilestoneRow;
import com.smartstudy.skills.ProjectRepository.NewMilestone;
import com.smartstudy.skills.ProjectRepository.ProjectRow;
import com.smartstudy.skills.SkillDtos.MilestoneDto;
import com.smartstudy.skills.SkillDtos.MilestoneResult;
import com.smartstudy.skills.SkillDtos.ProjectDto;
import com.smartstudy.skills.SkillDtos.ProjectInput;
import com.smartstudy.skills.SkillDtos.Submission;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Practical projects: from a curated template or the student's own. A submitted link is stored as text and never
 * fetched. Completing a milestone (self-checklist) is idempotent; XP and mastery evidence are added in later phases.
 */
@Service
public class ProjectService {

    private final ProjectRepository projects;
    private final TemplateProjects templates;
    private final SkillRoadmapService roadmaps;
    private final RoadmapRepository roadmapRepo;
    private final org.springframework.context.ApplicationEventPublisher events;

    public ProjectService(ProjectRepository projects, TemplateProjects templates, SkillRoadmapService roadmaps,
                          RoadmapRepository roadmapRepo, org.springframework.context.ApplicationEventPublisher events) {
        this.events = events;
        this.projects = projects;
        this.templates = templates;
        this.roadmaps = roadmaps;
        this.roadmapRepo = roadmapRepo;
    }

    public List<ProjectDto> list(UUID userId, UUID goalId) {
        return projects.list(userId, goalId).stream().map(this::dto).toList();
    }

    public ProjectDto get(UUID userId, UUID id) {
        return dto(require(userId, id));
    }

    @Transactional
    public ProjectDto create(UUID userId, ProjectInput in) {
        if (in.goalId() != null) {
            roadmaps.requireGoal(userId, in.goalId());
        }
        UUID id;
        if (in.templateKey() != null && !in.templateKey().isBlank()) {
            id = templates.create(userId, in.goalId(), in.templateKey().trim());
        } else {
            if (in.title() == null || in.title().isBlank()) {
                throw ValidationException.forField("title", "Give your project a title.");
            }
            if (in.milestones() == null || in.milestones().isEmpty()) {
                throw ValidationException.forField("milestones", "Add at least one milestone.");
            }
            id = projects.insert(userId, in.goalId(), null, in.title().trim(), SkillRepository.blankToNull(in.description()),
                    in.milestones().stream().map(m -> new NewMilestone(m.title().trim(), SkillRepository.blankToNull(m.description()),
                            m.checklist() == null ? List.of() : m.checklist().stream().map(String::trim).toList(), List.of(),
                            m.minutes() == null ? 120 : m.minutes())).toList());
        }
        if (in.goalId() != null) {
            roadmaps.rescheduleIfActive(userId, in.goalId(), "STUDENT_REQUEST", "A project was added to this goal");
        }
        return get(userId, id);
    }

    @Transactional
    public ProjectDto setStatus(UUID userId, UUID id, String status) {
        ProjectRow p = require(userId, id);
        projects.setStatus(userId, id, status);
        if (p.goalId() != null && !status.equals(p.status())) {
            roadmaps.rescheduleIfActive(userId, p.goalId(), "STUDENT_REQUEST",
                    "ARCHIVED".equals(status) ? "A project was archived" : "A project's status changed");
        }
        return get(userId, id);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        ProjectRow p = require(userId, id);
        projects.delete(userId, id);
        if (p.goalId() != null) {
            roadmaps.rescheduleIfActive(userId, p.goalId(), "STUDENT_REQUEST", "A project was removed");
        }
    }

    @Transactional
    public MilestoneDto submit(UUID userId, UUID projectId, UUID milestoneId, Submission s) {
        ProjectRow p = requireActive(userId, projectId);
        requireMilestone(userId, p.id(), milestoneId);
        if (blank(s.description()) && blank(s.link()) && blank(s.text())) {
            throw new ValidationException("Describe your work, add a link, or paste your text or code.");
        }
        projects.submit(milestoneId, new Submission(trim(s.description()), trim(s.link()), s.text()));
        return dto(requireMilestone(userId, p.id(), milestoneId));
    }

    /** Self-checklist: completing every item completes the milestone (once). */
    @Transactional
    public MilestoneResult selfCheck(UUID userId, UUID projectId, UUID milestoneId, List<Integer> checked) {
        ProjectRow p = requireActive(userId, projectId);
        MilestoneRow m = requireMilestone(userId, p.id(), milestoneId);
        TreeSet<Integer> items = new TreeSet<>(checked);
        if (!items.isEmpty() && items.last() >= m.checklist().size()) {
            throw ValidationException.forField("checkedItems", "That checklist item doesn't exist.");
        }
        projects.saveSelfCheck(milestoneId, List.copyOf(items));
        boolean all = items.size() == m.checklist().size();
        boolean newly = false;
        if (all) {
            newly = projects.complete(milestoneId);
            if (newly) {
                roadmapRepo.completeMilestoneItems(milestoneId);
                events.publishEvent(new com.smartstudy.motivation.LearningActionEvent(userId, "MILESTONE_COMPLETED", "SKILL", milestoneId,
                        null, null));
                if (projects.milestones(p.id()).stream().allMatch(x -> "COMPLETED".equals(x.status()))) {
                    projects.setStatus(userId, p.id(), "COMPLETED");
                }
            }
        }
        String message = all ? (newly ? "Milestone complete. Well done!" : "This milestone was already complete.")
                : "Ticked " + items.size() + " of " + m.checklist().size() + ". Tick every item to complete this milestone.";
        return new MilestoneResult(dto(requireMilestone(userId, p.id(), milestoneId)), newly, message);
    }

    private ProjectRow require(UUID userId, UUID id) {
        return projects.find(userId, id).orElseThrow(() -> new NotFoundException("The project"));
    }

    private ProjectRow requireActive(UUID userId, UUID id) {
        ProjectRow p = require(userId, id);
        if ("ARCHIVED".equals(p.status())) {
            throw new ValidationException("This project is archived. Restore it to keep working on it.");
        }
        return p;
    }

    private MilestoneRow requireMilestone(UUID userId, UUID projectId, UUID milestoneId) {
        return projects.milestone(userId, projectId, milestoneId).orElseThrow(() -> new NotFoundException("The milestone"));
    }

    private ProjectDto dto(ProjectRow p) {
        List<MilestoneDto> ms = projects.milestones(p.id()).stream().map(ProjectService::dto).toList();
        return new ProjectDto(p.id(), p.goalId(), p.templateKey(), p.title(), p.description(), p.status(), ms,
                (int) ms.stream().filter(m -> "COMPLETED".equals(m.status())).count(), p.version(), p.createdAt());
    }

    private static MilestoneDto dto(MilestoneRow m) {
        return new MilestoneDto(m.id(), m.orderIndex(), m.title(), m.description(), m.checklist(), m.linkedConceptIds(), m.minutes(),
                m.status(), m.submission(), m.feedback() == null ? List.of() : m.feedback().checkedItems(), m.submittedAt(),
                m.completedAt());
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String trim(String s) {
        return blank(s) ? null : s.trim();
    }
}
