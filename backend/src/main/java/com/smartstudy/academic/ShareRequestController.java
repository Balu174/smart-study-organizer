package com.smartstudy.academic;

import com.smartstudy.academic.ShareRequestService.PendingShareRequest;
import com.smartstudy.academic.ShareRequestService.ShareRequestDto;
import com.smartstudy.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Syllabus sharing")
public class ShareRequestController {

    public record Decision(@NotBlank String decision, @Size(max = 1000) String notes) {}

    private final ShareRequestService service;
    private final CurrentUser currentUser;

    public ShareRequestController(ShareRequestService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @PostMapping("/api/academic/curricula/{id}/share-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Offer your syllabus structure (not your files) to students on the same curriculum, after admin review")
    public ShareRequestDto request(@PathVariable UUID id) {
        return service.request(currentUser.id(), id);
    }

    @GetMapping("/api/academic/curricula/{id}/share-requests")
    public List<ShareRequestDto> mine(@PathVariable UUID id) {
        return service.forCurriculum(currentUser.id(), id);
    }

    @GetMapping("/api/admin/share-requests")
    public List<PendingShareRequest> pending() {
        return service.pending();
    }

    @PostMapping("/api/admin/share-requests/{id}/decision")
    public ShareRequestDto decide(@PathVariable UUID id, @Valid @RequestBody Decision body) {
        return service.decide(currentUser.id(), id, body.decision(), body.notes());
    }
}
