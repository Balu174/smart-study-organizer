package com.smartstudy.resource;

import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.resource.ResourceDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/resources")
@Tag(name = "Resources", description = "Resource organiser, links, feedback and recommendations with reasons")
public class ResourceController {

    private final ResourceService service;
    private final CurrentUser currentUser;

    public ResourceController(ResourceService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<Dto> list(@RequestParam(required = false) String q, @RequestParam(required = false) String type,
                          @RequestParam(required = false) String targetType, @RequestParam(required = false) UUID targetId) {
        return service.list(currentUser.id(), q, type, targetType, targetId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Dto create(@Valid @RequestBody Input body) {
        return service.create(currentUser.id(), body);
    }

    @GetMapping("/recommendations")
    @Operation(summary = "Curated and own resources for a topic or goal, ranked, each with a plain-language reason")
    public Recommendations recommendations(@RequestParam(required = false) UUID conceptId, @RequestParam(required = false) UUID goalId) {
        return service.recommendations(currentUser.id(), conceptId, goalId);
    }

    @GetMapping("/{id}")
    public Dto get(@PathVariable UUID id) {
        return service.get(currentUser.id(), id);
    }

    @PutMapping("/{id}")
    public Dto update(@PathVariable UUID id, @Valid @RequestBody Input body) {
        return service.update(currentUser.id(), id, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/links")
    @ResponseStatus(HttpStatus.CREATED)
    public Dto addLink(@PathVariable UUID id, @Valid @RequestBody LinkInput body) {
        return service.addLink(currentUser.id(), id, body);
    }

    @DeleteMapping("/{id}/links/{linkId}")
    public ResponseEntity<Void> removeLink(@PathVariable UUID id, @PathVariable UUID linkId) {
        service.removeLink(currentUser.id(), id, linkId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/feedback")
    public Dto feedback(@PathVariable UUID id, @Valid @RequestBody FeedbackInput body) {
        return service.feedback(currentUser.id(), id, body);
    }
}
