package com.smartstudy.studio;

import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Learning Studio")
public class StudioController {

    public record VariantRequest(String control, String mode) {}

    public record ProgressRequest(Integer lastBlockIndex, Integer checkpointsPassed, Boolean completed, String control) {}

    public record ReportRequest(String targetType, UUID targetId, String reason) {}

    private final LessonService lessons;
    private final CurrentUser currentUser;

    public StudioController(LessonService lessons, CurrentUser currentUser) {
        this.lessons = lessons;
        this.currentUser = currentUser;
    }

    @GetMapping("/studio/concepts/{conceptId}/lesson")
    @Operation(summary = "The lesson for a topic: curated, your cached AI lesson, or a background job (202) when AI is connected. Without AI: status AI_SETUP_NEEDED.")
    public ResponseEntity<Map<String, Object>> lesson(@PathVariable UUID conceptId, @RequestParam(required = false) String level,
                                                      @RequestParam(required = false) String style, @RequestParam(required = false) String mode) {
        Map<String, Object> m = lessons.get(currentUser.id(), conceptId, level, style, mode);
        return ResponseEntity.status("GENERATING".equals(m.get("status")) ? HttpStatus.ACCEPTED : HttpStatus.OK).body(m);
    }

    @GetMapping("/studio/lesson-jobs/{jobId}")
    @Operation(summary = "Progress of a lesson being written; READY includes the lesson")
    public Map<String, Object> job(@PathVariable UUID jobId, @RequestParam(required = false) String mode) {
        return lessons.job(currentUser.id(), jobId, mode);
    }

    @PostMapping("/studio/lessons/{lessonId}/variant")
    @Operation(summary = "Explain differently: SIMPLER, MORE_DETAIL, REAL_WORLD, VISUAL, STEP_BY_STEP, ADVANCED or MORE_PRACTICE (needs AI)")
    public Map<String, Object> variant(@PathVariable UUID lessonId, @RequestBody VariantRequest body) {
        return lessons.variant(currentUser.id(), lessonId, body.control(), body.mode());
    }

    @PutMapping("/studio/lessons/{lessonId}/progress")
    @Operation(summary = "Save reading progress (and count a lesson control use)")
    public ResponseEntity<Void> progress(@PathVariable UUID lessonId, @RequestBody ProgressRequest body) {
        lessons.saveProgress(currentUser.id(), lessonId, body.lastBlockIndex() == null ? 0 : body.lastBlockIndex(),
                body.checkpointsPassed() == null ? 0 : body.checkpointsPassed(), Boolean.TRUE.equals(body.completed()), body.control());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/content-reports")
    @Operation(summary = "Report a wrong lesson or question")
    public ResponseEntity<Void> report(@RequestBody ReportRequest body) {
        lessons.report(currentUser.id(), body.targetType(), body.targetId());
        return ResponseEntity.accepted().build();
    }
}
