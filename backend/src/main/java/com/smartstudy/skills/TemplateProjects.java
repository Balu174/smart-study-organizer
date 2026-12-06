package com.smartstudy.skills;

import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.skills.ProjectRepository.NewMilestone;
import com.smartstudy.skills.SkillDtos.ProjectTemplate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Turns a curated project template into the student's own project (milestones linked to the track's concepts). */
@Component
public class TemplateProjects {

    private final SkillRepository skills;
    private final ProjectRepository projects;

    public TemplateProjects(SkillRepository skills, ProjectRepository projects) {
        this.skills = skills;
        this.projects = projects;
    }

    public UUID create(UUID userId, UUID goalId, String templateKey) {
        ProjectTemplate t = skills.template(templateKey).orElseThrow(() -> new NotFoundException("The project template"));
        UUID trackId = skills.templateTrack(templateKey).orElseThrow();
        Map<String, UUID> ids = skills.conceptIdsByKey(trackId);
        List<NewMilestone> milestones = t.milestones().stream().map(m -> new NewMilestone(m.title(), m.description(),
                m.checklist() == null ? List.of() : m.checklist(),
                (m.concepts() == null ? List.<String>of() : m.concepts()).stream().map(ids::get).filter(Objects::nonNull).toList(),
                Math.max(10, Math.min(600, m.minutes())))).toList();
        return projects.insert(userId, goalId, t.key(), t.title(), t.description(), milestones);
    }

    /** The goal's project for this template, created the first time a track roadmap needs it. */
    public UUID ensure(UUID userId, UUID goalId, String templateKey) {
        return projects.forGoalAndTemplate(userId, goalId, templateKey).map(ProjectRepository.ProjectRow::id)
                .orElseGet(() -> create(userId, goalId, templateKey));
    }
}
