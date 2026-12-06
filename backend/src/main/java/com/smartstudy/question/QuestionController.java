package com.smartstudy.question;

import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.common.web.PageResult;
import com.smartstudy.question.QuestionDtos.Patterns;
import com.smartstudy.question.QuestionDtos.QuestionDto;
import com.smartstudy.question.QuestionDtos.QuestionInput;
import com.smartstudy.question.QuestionRepository.Filter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/questions")
@Tag(name = "Question bank")
public class QuestionController {

    private final QuestionService questions;
    private final CurrentUser currentUser;

    public QuestionController(QuestionService questions, CurrentUser currentUser) {
        this.questions = questions;
        this.currentUser = currentUser;
    }

    @GetMapping
    @Operation(summary = "Your questions plus curated ones. Filters: subjectId, unitId, conceptId, marks, type, year, origin, q")
    public PageResult<QuestionDto> list(@RequestParam(required = false) UUID subjectId, @RequestParam(required = false) UUID unitId,
                                        @RequestParam(required = false) UUID conceptId, @RequestParam(required = false) BigDecimal marks,
                                        @RequestParam(required = false) String type, @RequestParam(required = false) Integer year,
                                        @RequestParam(required = false) String origin, @RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
                                        @RequestParam(required = false) String sort) {
        Filter f = new Filter(subjectId, unitId, conceptId, marks, blank(type), year, blank(origin), blank(q));
        return questions.list(currentUser.id(), f, sort, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionDto create(@Valid @RequestBody QuestionInput body) {
        return questions.create(currentUser.id(), body);
    }

    @GetMapping("/patterns")
    @Operation(summary = "How often units/topics appeared in the previous-year papers you added (descriptive, never predictive)")
    public Patterns patterns(@RequestParam UUID subjectId) {
        return questions.patterns(currentUser.id(), subjectId);
    }

    @PostMapping("/generate-similar")
    @Operation(summary = "AI practice question (needs AI configured)")
    public void generateSimilar() {
        questions.requireAi(currentUser.id(), null);
    }

    @GetMapping("/{id}")
    public QuestionDto get(@PathVariable UUID id) {
        return questions.get(currentUser.id(), id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit your own question. Send the version you edited in the If-Match header.")
    public QuestionDto update(@PathVariable UUID id, @RequestHeader("If-Match") int version, @Valid @RequestBody QuestionInput body) {
        return questions.update(currentUser.id(), id, version, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        questions.delete(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/concept-suggestions")
    @Operation(summary = "AI topic suggestions (needs AI configured); without AI, tag topics yourself")
    public QuestionService.TopicSuggestions conceptSuggestions(@PathVariable UUID id) {
        return questions.suggestTopics(currentUser.id(), id);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
