package com.smartstudy.companion.controller;

import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.companion.dto.CompanionDtos.ConversationDto;
import com.smartstudy.companion.dto.CompanionDtos.MessageDto;
import com.smartstudy.companion.dto.CompanionDtos.NewConversation;
import com.smartstudy.companion.dto.CompanionDtos.Overview;
import com.smartstudy.companion.dto.CompanionDtos.SendMessage;
import com.smartstudy.companion.service.TutorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.core.task.TaskExecutor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/companion")
@Tag(name = "Companion", description = "AI companion conversations")
public class ConversationController {

    private final TutorService tutor;
    private final CurrentUser currentUser;
    private final TaskExecutor executor;

    public ConversationController(TutorService tutor, CurrentUser currentUser,
                                  @Qualifier(com.smartstudy.common.jobs.JobsConfig.JOBS_EXECUTOR) TaskExecutor executor) {
        this.tutor = tutor;
        this.currentUser = currentUser;
        this.executor = executor;
    }

    @GetMapping("/overview")
    @Operation(summary = "Panel start state: greeting, links, and whether AI is on")
    public Overview overview() {
        return tutor.overview(currentUser.id());
    }

    @GetMapping("/conversations")
    public List<ConversationDto> list(@RequestParam(required = false) String contextType, @RequestParam(required = false) UUID contextId) {
        return tutor.list(currentUser.id(), contextType, contextId);
    }

    @PostMapping("/conversations")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
    public ConversationDto create(@Valid @RequestBody(required = false) NewConversation body) {
        return tutor.create(currentUser.id(), body == null ? new NewConversation(null, null, null) : body);
    }

    @GetMapping("/conversations/{id}/messages")
    public List<MessageDto> messages(@PathVariable UUID id) {
        return tutor.messages(currentUser.id(), id);
    }

    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        tutor.delete(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }

    /** {@code ?stream=false} returns the finished message as JSON; otherwise a text/event-stream (delta, done, error). */
    @PostMapping(value = "/conversations/{id}/messages", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.TEXT_EVENT_STREAM_VALUE})
    public Object send(@PathVariable UUID id, @Valid @RequestBody SendMessage body, @RequestParam(defaultValue = "true") boolean stream) {
        UUID userId = currentUser.id();
        if (!stream) {
            return tutor.send(userId, id, body, null);
        }
        tutor.preflight(userId, id);   // 404 / 503 as normal errors before the stream opens
        SseEmitter emitter = new SseEmitter(120_000L);
        executor.execute(() -> {
            try {
                MessageDto done = tutor.send(userId, id, body, piece -> sendEvent(emitter, "delta", java.util.Map.of("text", piece)));
                sendEvent(emitter, "done", done);
                emitter.complete();
            } catch (com.smartstudy.common.exception.AppException e) {
                sendEvent(emitter, "error", java.util.Map.of("code", e.getCode(), "message", e.getMessage()));
                emitter.complete();
            } catch (RuntimeException e) {
                sendEvent(emitter, "error", java.util.Map.of("code", "AI_PROVIDER_ERROR", "message", "The AI service had a problem. Please try again."));
                emitter.complete();
            }
        });
        return emitter;
    }

    private static void sendEvent(SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            // The browser went away; the answer is still saved by the service.
        }
    }
}
