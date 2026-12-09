package com.smartstudy.admin;

import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Admin console API. Everything under /api/admin/** is limited to the ADMIN role by the security configuration. */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin", description = "Verification queues, content reports, curated resources, usage (never student content)")
public class AdminController {

    public record Decision(String decision, String notes) {}

    public record ReviewRequest(String status, String notes) {}

    public record PasswordResetRequest(String email, String temporaryPassword) {}

    public record CuratedRequest(Map<String, Object> resource, List<Map<String, String>> links) {}

    private final AdminService service;
    private final CurrentUser currentUser;

    public AdminController(AdminService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping("/overview")
    @Operation(summary = "User counts, AI usage and estimated cost by feature and day, and the sizes of the queues")
    public Map<String, Object> overview() {
        return service.overview();
    }

    @PostMapping("/users/password-reset")
    @Operation(summary = "Set a one-time temporary password for a student (R-05); they must choose a new one at their next sign-in")
    public ResponseEntity<Void> resetPassword(@RequestBody PasswordResetRequest body) {
        service.resetPassword(currentUser.id(), body.email(), body.temporaryPassword());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/catalog/pending")
    public List<Map<String, Object>> pendingCatalog() {
        return service.pendingCatalog();
    }

    @PostMapping("/catalog/{kind}/{id}/decision")
    public ResponseEntity<Void> decideCatalog(@PathVariable String kind, @PathVariable UUID id, @RequestBody Decision body) {
        service.decideCatalog(currentUser.id(), kind, id, body.decision(), body.notes());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/reports")
    public List<Map<String, Object>> reports(@RequestParam(required = false, defaultValue = "OPEN") String status) {
        return service.reports(status);
    }

    @PostMapping("/reports/{id}/resolve")
    public ResponseEntity<Void> resolve(@PathVariable UUID id, @RequestBody ReviewRequest body) {
        service.resolveReport(currentUser.id(), id, body.status(), body.notes());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/resources")
    public List<Map<String, Object>> resources() {
        return service.curatedResources();
    }

    @PostMapping("/resources")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createResource(@RequestBody CuratedRequest body) {
        return Map.of("id", service.createCurated(currentUser.id(), body.resource(), body.links()));
    }

    @PostMapping("/resources/{id}/review")
    public ResponseEntity<Void> review(@PathVariable UUID id, @RequestBody ReviewRequest body) {
        service.reviewResource(currentUser.id(), id, body.status(), body.notes());
        return ResponseEntity.noContent().build();
    }
}
