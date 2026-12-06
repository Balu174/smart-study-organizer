package com.smartstudy.practice;

import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.practice.PracticeService.AnswerRequest;
import com.smartstudy.practice.PracticeService.StartRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/practice")
@Tag(name = "Practice and assessment")
public class PracticeController {

    public record DraftRequest(String content) {}

    public record RunRequest(UUID questionId, String source, String stdin) {}

    private final PracticeService practice;
    private final CurrentUser currentUser;

    public PracticeController(PracticeService practice, CurrentUser currentUser) {
        this.practice = practice;
        this.currentUser = currentUser;
    }

    @PostMapping("/sessions")
    @Operation(summary = "Start a session: LESSON_CHECK (questionIds), PRACTICE, QUIZ, DIAGNOSTIC, RETENTION_CHECK (conceptId), MOCK_EXAM (examId), PYQ_PRACTICE (subjectId)")
    public ResponseEntity<Map<String, Object>> start(@RequestBody StartRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(practice.start(currentUser.id(), body));
    }

    @GetMapping("/sessions")
    @Operation(summary = "Your recent sessions")
    public List<Map<String, Object>> recent() {
        return practice.recent(currentUser.id());
    }

    @GetMapping("/sessions/{id}")
    @Operation(summary = "A session with its questions (no answers) and your progress; use it to resume after re-login")
    public Map<String, Object> get(@PathVariable UUID id) {
        return practice.get(currentUser.id(), id);
    }

    @PostMapping("/sessions/{id}/answers")
    @Operation(summary = "Answer one question. The response shape depends on the question type")
    public Map<String, Object> answer(@PathVariable UUID id, @RequestBody AnswerRequest body) {
        return practice.answer(currentUser.id(), id, body);
    }

    @PostMapping("/sessions/{id}/questions/{questionId}/hint")
    @Operation(summary = "The next hint (counted; off in mock exams)")
    public Map<String, Object> hint(@PathVariable UUID id, @PathVariable UUID questionId) {
        return practice.hint(currentUser.id(), id, questionId);
    }

    @PostMapping("/sessions/{id}/questions/{questionId}/solution")
    @Operation(summary = "Show the solution (marks the attempt as assisted)")
    public Map<String, Object> solution(@PathVariable UUID id, @PathVariable UUID questionId) {
        return practice.solution(currentUser.id(), id, questionId);
    }

    @PostMapping("/sessions/{id}/questions/{questionId}/explain-mistake")
    @Operation(summary = "Ask the AI to explain a wrong answer (needs AI)")
    public Map<String, Object> explain(@PathVariable UUID id, @PathVariable UUID questionId) {
        return practice.explainMistake(currentUser.id(), id, questionId);
    }

    @PostMapping("/sessions/{id}/complete")
    @Operation(summary = "Finish the session and get the results")
    public Map<String, Object> complete(@PathVariable UUID id) {
        return practice.complete(currentUser.id(), id);
    }

    @GetMapping("/sessions/{id}/results")
    @Operation(summary = "Results of a finished session: score, per-topic breakdown, mistakes, next steps")
    public Map<String, Object> results(@PathVariable UUID id) {
        return practice.results(currentUser.id(), id);
    }

    @PutMapping("/drafts/{questionId}")
    @Operation(summary = "Autosave a written-answer draft")
    public ResponseEntity<Void> saveDraft(@PathVariable UUID questionId, @RequestBody DraftRequest body) {
        practice.saveDraft(currentUser.id(), questionId, body.content());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/drafts/{questionId}")
    @Operation(summary = "Your saved draft for a question")
    public Map<String, Object> draft(@PathVariable UUID questionId) {
        return practice.draft(currentUser.id(), questionId);
    }

    @PostMapping("/code/run")
    @Operation(summary = "Run code once in the sandbox (503 CODE_RUNNER_NOT_CONFIGURED when no runner is set up)")
    public Map<String, Object> run(@RequestBody RunRequest body) {
        return practice.runCode(currentUser.id(), body.questionId(), body.source(), body.stdin());
    }
}
