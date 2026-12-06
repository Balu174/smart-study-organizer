package com.smartstudy.connections;

import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.connections.ConnectionService.ConnectionDto;
import com.smartstudy.connections.ConnectionService.SuggestRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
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
@RequestMapping("/api/connections")
@Tag(name = "Connections", description = "College ↔ skill connections")
public class ConnectionController {

    private final ConnectionService service;
    private final CurrentUser currentUser;

    public ConnectionController(ConnectionService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<ConnectionDto> list(@RequestParam UUID subjectId) {
        return service.forSubject(currentUser.id(), subjectId);
    }

    @PostMapping("/suggest")
    @Operation(summary = "AI connection suggestions for one subject (needs AI configured)")
    public List<ConnectionDto> suggest(@Valid @RequestBody SuggestRequest body) {
        return service.suggest(currentUser.id(), body.subjectId());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> dismiss(@PathVariable UUID id) {
        service.dismiss(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}
