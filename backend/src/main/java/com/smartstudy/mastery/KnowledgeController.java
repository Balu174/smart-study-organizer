package com.smartstudy.mastery;

import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Knowledge maps, mastery and gaps")
public class KnowledgeController {

    private final KnowledgeService knowledge;
    private final GapService gaps;
    private final ProgressService progress;
    private final CurrentUser currentUser;

    public KnowledgeController(KnowledgeService knowledge, GapService gaps, ProgressService progress, CurrentUser currentUser) {
        this.knowledge = knowledge;
        this.gaps = gaps;
        this.progress = progress;
        this.currentUser = currentUser;
    }

    @GetMapping("/knowledge-map")
    @Operation(summary = "Nodes, edges and states for one map: ?domain=ACADEMIC&subjectId= or ?domain=SKILL&trackId= / &goalId=")
    public Map<String, Object> map(@RequestParam String domain, @RequestParam(required = false) UUID subjectId,
                                   @RequestParam(required = false) UUID trackId, @RequestParam(required = false) UUID goalId) {
        return knowledge.map(currentUser.id(), domain, subjectId, trackId, goalId);
    }

    @GetMapping("/knowledge-map/scopes")
    @Operation(summary = "Subjects (ACADEMIC) or skill tracks and goals (SKILL) that can be mapped")
    public List<Map<String, Object>> scopes(@RequestParam String domain) {
        return knowledge.scopes(currentUser.id(), domain);
    }

    @GetMapping("/concepts/{id}")
    @Operation(summary = "Concept detail: mastery, why this status, adaptations, prerequisites and dependants")
    public Map<String, Object> concept(@PathVariable UUID id) {
        return knowledge.concept(currentUser.id(), id);
    }

    public record PrerequisiteRequest(UUID prerequisiteId, String strength) {}

    @PostMapping("/concepts/{id}/prerequisites")
    @Operation(summary = "Add your own prerequisite link (cycles are rejected with 409 PREREQUISITE_CYCLE)")
    public ResponseEntity<Map<String, Object>> addPrerequisite(@PathVariable UUID id, @RequestBody PrerequisiteRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(knowledge.addPrerequisite(currentUser.id(), id, body.prerequisiteId(), body.strength()));
    }

    @DeleteMapping("/concepts/{id}/prerequisites/{pid}")
    @Operation(summary = "Remove a prerequisite link you added")
    public ResponseEntity<Void> removePrerequisite(@PathVariable UUID id, @PathVariable UUID pid) {
        knowledge.removePrerequisite(currentUser.id(), id, pid);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/concepts/{id}/prerequisites/{pid}/confirm")
    @Operation(summary = "Confirm a suggested prerequisite link")
    public Map<String, Object> confirmPrerequisite(@PathVariable UUID id, @PathVariable UUID pid) {
        return knowledge.confirmPrerequisite(currentUser.id(), id, pid);
    }

    @PostMapping("/concepts/{id}/pace")
    @Operation(summary = "Go slower / Go faster / Let the system decide, plus difficulty and explanation-style preferences")
    public Map<String, Object> pace(@PathVariable UUID id, @RequestBody KnowledgeService.PaceRequest body) {
        return knowledge.pace(currentUser.id(), id, body);
    }

    @PostMapping("/gaps/diagnose")
    @Operation(summary = "Start (or resume) a knowledge-gap check for a topic")
    public ResponseEntity<Map<String, Object>> diagnose(@RequestBody GapService.DiagnoseRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(gaps.diagnose(currentUser.id(), body));
    }

    @GetMapping("/gaps/{id}")
    @Operation(summary = "A gap check and its current step")
    public Map<String, Object> gap(@PathVariable UUID id) {
        return gaps.get(currentUser.id(), id);
    }

    @PostMapping("/gaps/{id}/answer")
    @Operation(summary = "Move the gap check on once the current step's work is done (diagnostic answered, gap studied, re-check answered)")
    public Map<String, Object> answer(@PathVariable UUID id) {
        return gaps.answer(currentUser.id(), id);
    }

    @GetMapping("/progress")
    @Operation(summary = "Learning progress for one journey: ?domain=ACADEMIC or SKILL (never combined)")
    public Map<String, Object> progress(@RequestParam String domain) {
        return progress.progress(currentUser.id(), domain);
    }
}
