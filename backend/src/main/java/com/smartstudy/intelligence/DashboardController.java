package com.smartstudy.intelligence;

import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard", description = "What should I do next? How am I progressing? What's coming up? What can I explore?")
public class DashboardController {

    public record SnoozeRequest(Integer days) {}

    private final DashboardService service;
    private final NextActivityService next;
    private final CurrentUser currentUser;

    public DashboardController(DashboardService service, NextActivityService next, CurrentUser currentUser) {
        this.service = service;
        this.next = next;
        this.currentUser = currentUser;
    }

    @GetMapping
    @Operation(summary = "The aggregated dashboard for the signed-in student")
    public DashboardResponse dashboard() {
        return service.build(currentUser.id());
    }

    @GetMapping("/lanes/{lane}")
    @Operation(summary = "Every ranked item of one lane (MUST, SHOULD or EXPLORE)")
    public List<DashboardResponse.LaneItem> lane(@PathVariable String lane) {
        return service.lane(currentUser.id(), lane.toUpperCase());
    }

    @PostMapping("/items/{ref}/pin")
    public ResponseEntity<Void> pin(@PathVariable String ref) {
        next.act(currentUser.id(), ref, "PIN", null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/items/{ref}/snooze")
    public ResponseEntity<Void> snooze(@PathVariable String ref, @RequestBody(required = false) SnoozeRequest body) {
        next.act(currentUser.id(), ref, "SNOOZE", body == null ? null : body.days());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/items/{ref}/skip")
    public ResponseEntity<Void> skip(@PathVariable String ref) {
        next.act(currentUser.id(), ref, "SKIP", null);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/items/{ref}")
    @Operation(summary = "Undo a pin, snooze or skip")
    public ResponseEntity<Void> clear(@PathVariable String ref) {
        next.clear(currentUser.id(), ref);
        return ResponseEntity.noContent().build();
    }
}
