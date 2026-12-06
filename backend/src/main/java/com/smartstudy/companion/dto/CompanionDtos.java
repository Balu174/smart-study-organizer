package com.smartstudy.companion.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CompanionDtos {

    private CompanionDtos() {}

    public record NewConversation(
            @Pattern(regexp = "ACADEMIC|SKILL|GENERAL") String domain,
            @Pattern(regexp = "GENERAL|CONCEPT|QUESTION|EXAM|GOAL|DOCUMENT") String contextType,
            UUID contextId) {}

    public record ConversationDto(UUID id, String domain, String contextType, UUID contextId, String title, Instant updatedAt) {}

    /** What page the student is on and whether a graded attempt is running (the server tells the prompt). */
    public record PageContext(@Size(max = 40) String section, @Size(max = 200) String path, boolean gradedAttemptActive) {}

    public record SendMessage(
            @NotBlank(message = "Type a message first.") @Size(max = 4000, message = "Keep messages under 4000 characters.") String content,
            PageContext page) {}

    /** A button the student may click; the tutor never performs these itself. */
    public record Action(String action, String path, String label, UUID conceptId) {}

    public record MessageDto(UUID id, String role, String content, List<Action> actions, Instant createdAt) {}

    public record QuickLink(String label, String path) {}

    /** Panel start state: greeting (template text, NOT written by AI), links, and whether the AI tutor is on. */
    public record Overview(boolean aiAvailable, String greeting, String notice, List<QuickLink> links, List<String> chips) {}
}
