package com.smartstudy.motivation;

import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/motivation")
@Tag(name = "Motivation", description = "Streak, XP, badges, missions and the weekly goal (all rules run on the server)")
public class MotivationController {

    public record WeeklyGoalRequest(@Min(0) @Max(6000) int targetMinutes, @Min(0) @Max(500) int targetItems) {}

    private final MotivationService service;
    private final CurrentUser currentUser;

    public MotivationController(MotivationService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping("/summary")
    @Operation(summary = "Streak, XP, badges, today's missions, weekly goal and the day's gentle reminder")
    public Map<String, Object> summary() {
        return service.summary(currentUser.id());
    }

    @PutMapping("/weekly-goal")
    public Map<String, Object> weeklyGoal(@Valid @RequestBody WeeklyGoalRequest body) {
        return service.setWeeklyGoal(currentUser.id(), body.targetMinutes(), body.targetItems());
    }

    @PostMapping("/reminder/dismiss")
    public ResponseEntity<Void> dismiss() {
        service.dismissReminder(currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
