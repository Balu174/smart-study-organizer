package com.smartstudy.planner;

import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.planner.PlanDtos.ChangeDto;
import com.smartstudy.planner.PlanDtos.ItemResult;
import com.smartstudy.planner.PlanDtos.PlanDto;
import com.smartstudy.planner.PlanDtos.ReadinessDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Exam plans and readiness")
public class ExamPlanController {

    private final ExamPlanService plans;
    private final CurrentUser currentUser;

    public ExamPlanController(ExamPlanService plans, CurrentUser currentUser) {
        this.plans = plans;
        this.currentUser = currentUser;
    }

    @PostMapping("/api/academic/exams/{id}/plan")
    @Operation(summary = "Generate (or regenerate) the plan; body: mode and optional minutes per weekday")
    public PlanDto generate(@PathVariable UUID id, @Valid @RequestBody(required = false) PlanDtos.GenerateInput body) {
        return plans.generate(currentUser.id(), id, body);
    }

    @GetMapping("/api/academic/exams/{id}/plan")
    public PlanDto plan(@PathVariable UUID id) {
        return plans.get(currentUser.id(), id);
    }

    @PostMapping("/api/academic/exams/{id}/plan/replan")
    @Operation(summary = "Fit the remaining sessions again (finished sessions are kept). 204 when nothing changes.")
    public ResponseEntity<ChangeDto> replan(@PathVariable UUID id) {
        ChangeDto c = plans.replan(currentUser.id(), id);
        return c == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(c);
    }

    @GetMapping("/api/academic/exams/{id}/plan/changes")
    public List<ChangeDto> changes(@PathVariable UUID id) {
        return plans.changes(currentUser.id(), id);
    }

    @PostMapping("/api/academic/exams/{id}/plan/changes/{changeId}/accept")
    public PlanDto accept(@PathVariable UUID id, @PathVariable UUID changeId) {
        return plans.decide(currentUser.id(), id, changeId, true);
    }

    @PostMapping("/api/academic/exams/{id}/plan/changes/{changeId}/reject")
    @Operation(summary = "\"Keep my plan\"")
    public PlanDto reject(@PathVariable UUID id, @PathVariable UUID changeId) {
        return plans.decide(currentUser.id(), id, changeId, false);
    }

    @PatchMapping("/api/roadmaps/items/{itemId}")
    public ItemResult updateItem(@PathVariable UUID itemId, @Valid @RequestBody PlanDtos.ItemPatch body) {
        return plans.updateItem(currentUser.id(), itemId, body);
    }

    @GetMapping("/api/academic/exams/{id}/readiness")
    public ReadinessDto readiness(@PathVariable UUID id) {
        return plans.readiness(currentUser.id(), id);
    }
}
