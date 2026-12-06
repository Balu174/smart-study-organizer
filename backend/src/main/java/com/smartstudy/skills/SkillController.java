package com.smartstudy.skills;

import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.skills.SkillDtos.ConceptInput;
import com.smartstudy.skills.SkillDtos.GoalConcept;
import com.smartstudy.skills.SkillDtos.GoalDto;
import com.smartstudy.skills.SkillDtos.GoalInput;
import com.smartstudy.skills.SkillDtos.GoalSaved;
import com.smartstudy.skills.SkillDtos.MilestoneDto;
import com.smartstudy.skills.SkillDtos.MilestoneResult;
import com.smartstudy.skills.SkillDtos.ProjectDto;
import com.smartstudy.skills.SkillDtos.ProjectInput;
import com.smartstudy.skills.SkillDtos.SkillRoadmap;
import com.smartstudy.skills.SkillDtos.TrackDetail;
import com.smartstudy.skills.SkillDtos.TrackSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/skills")
@Tag(name = "My Skill Development")
public class SkillController {

    private final SkillService skills;
    private final SkillRoadmapService roadmaps;
    private final ProjectService projects;
    private final CurrentUser currentUser;

    public SkillController(SkillService skills, SkillRoadmapService roadmaps, ProjectService projects, CurrentUser currentUser) {
        this.skills = skills;
        this.roadmaps = roadmaps;
        this.projects = projects;
        this.currentUser = currentUser;
    }

    // ---------- tracks

    @GetMapping("/tracks")
    @Operation(summary = "Skill tracks (curated first); filter by category or search text")
    public List<TrackSummary> tracks(@RequestParam(required = false) String category, @RequestParam(required = false) String q) {
        return skills.tracks(currentUser.id(), category, q);
    }

    @GetMapping("/tracks/{id}")
    @Operation(summary = "A track with its concept graph and project templates")
    public TrackDetail track(@PathVariable UUID id) {
        return skills.track(currentUser.id(), id);
    }

    // ---------- goals

    @GetMapping("/goals")
    public List<GoalDto> goals(@RequestParam(required = false) String status) {
        return skills.goals(currentUser.id(), status);
    }

    @PostMapping("/goals")
    @ResponseStatus(HttpStatus.CREATED)
    public GoalDto create(@Valid @RequestBody GoalInput body) {
        return skills.create(currentUser.id(), body);
    }

    @GetMapping("/goals/{id}")
    public GoalDto goal(@PathVariable UUID id) {
        return skills.goal(currentUser.id(), id);
    }

    @PutMapping("/goals/{id}")
    @Operation(summary = "Edit, pause, complete or archive a goal. A weekly-time change reschedules the roadmap (reason returned).")
    public GoalSaved update(@PathVariable UUID id, @Valid @RequestBody GoalInput body) {
        return skills.update(currentUser.id(), id, body);
    }

    @DeleteMapping("/goals/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        skills.delete(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/goals/{id}/placement")
    @Operation(summary = "Placement check — not available yet (501 COMING_LATER)")
    public void placement(@PathVariable UUID id) {
        skills.placement(currentUser.id(), id);
    }

    // ---------- manual roadmap builder

    @GetMapping("/goals/{id}/concepts")
    public List<GoalConcept> concepts(@PathVariable UUID id) {
        return skills.concepts(currentUser.id(), id);
    }

    @PostMapping("/goals/{id}/concepts")
    @ResponseStatus(HttpStatus.CREATED)
    public List<GoalConcept> addConcept(@PathVariable UUID id, @Valid @RequestBody ConceptInput body) {
        return skills.addConcept(currentUser.id(), id, body);
    }

    @PutMapping("/goals/{id}/concepts/{conceptId}")
    public List<GoalConcept> updateConcept(@PathVariable UUID id, @PathVariable UUID conceptId, @Valid @RequestBody ConceptInput body) {
        return skills.updateConcept(currentUser.id(), id, conceptId, body);
    }

    @DeleteMapping("/goals/{id}/concepts/{conceptId}")
    public List<GoalConcept> deleteConcept(@PathVariable UUID id, @PathVariable UUID conceptId) {
        return skills.deleteConcept(currentUser.id(), id, conceptId);
    }

    @PutMapping("/goals/{id}/concepts/order")
    public List<GoalConcept> reorder(@PathVariable UUID id, @Valid @RequestBody SkillDtos.OrderInput body) {
        return skills.reorder(currentUser.id(), id, body.conceptIds());
    }

    // ---------- roadmap

    @PostMapping("/goals/{id}/roadmap")
    @Operation(summary = "Build the roadmap: TRACK (curated track), MANUAL (your topics) or AI (needs AI configured)")
    public SkillRoadmap generate(@PathVariable UUID id, @Valid @RequestBody SkillDtos.RoadmapRequest body) {
        return roadmaps.generate(currentUser.id(), id, body.mode());
    }

    @PostMapping("/goals/{id}/roadmap/ai-proposal")
    @Operation(summary = "AI proposes topics for a custom goal (nothing is saved; needs AI configured)")
    public RoadmapProposal proposal(@PathVariable UUID id) {
        return roadmaps.proposeWithAi(currentUser.id(), id);
    }

    @PostMapping("/goals/{id}/roadmap/ai-proposal/accept")
    @Operation(summary = "Save the reviewed proposal as the goal's topics and build the roadmap")
    public SkillRoadmap acceptProposal(@PathVariable UUID id, @Valid @RequestBody RoadmapProposal body) {
        return roadmaps.acceptProposal(currentUser.id(), id, body);
    }

    @GetMapping("/goals/{id}/roadmap")
    public SkillRoadmap roadmap(@PathVariable UUID id) {
        return roadmaps.get(currentUser.id(), id);
    }

    @PostMapping("/goals/{id}/roadmap/reschedule")
    @Operation(summary = "Fit the unfinished work into the coming weeks again")
    public SkillRoadmap reschedule(@PathVariable UUID id) {
        return roadmaps.rescheduleNow(currentUser.id(), id);
    }

    // ---------- projects

    @GetMapping("/projects")
    public List<ProjectDto> projects(@RequestParam(required = false) UUID goalId) {
        return projects.list(currentUser.id(), goalId);
    }

    @PostMapping("/projects")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Start a project from a template (templateKey) or your own (title + milestones)")
    public ProjectDto createProject(@Valid @RequestBody ProjectInput body) {
        return projects.create(currentUser.id(), body);
    }

    @GetMapping("/projects/{id}")
    public ProjectDto project(@PathVariable UUID id) {
        return projects.get(currentUser.id(), id);
    }

    @PatchMapping("/projects/{id}")
    public ProjectDto projectStatus(@PathVariable UUID id, @Valid @RequestBody SkillDtos.StatusInput body) {
        return projects.setStatus(currentUser.id(), id, body.status());
    }

    @DeleteMapping("/projects/{id}")
    public ResponseEntity<Void> deleteProject(@PathVariable UUID id) {
        projects.delete(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/projects/{id}/milestones/{milestoneId}/submission")
    @Operation(summary = "Submit work: a description, a link (stored, never opened by the server) or text/code")
    public MilestoneDto submit(@PathVariable UUID id, @PathVariable UUID milestoneId, @Valid @RequestBody SkillDtos.Submission body) {
        return projects.submit(currentUser.id(), id, milestoneId, body);
    }

    @PostMapping("/projects/{id}/milestones/{milestoneId}/self-check")
    @Operation(summary = "Tick checklist items; ticking all completes the milestone once")
    public MilestoneResult selfCheck(@PathVariable UUID id, @PathVariable UUID milestoneId,
                                     @Valid @RequestBody SkillDtos.SelfCheck body) {
        return projects.selfCheck(currentUser.id(), id, milestoneId, body.checkedItems());
    }
}
