package com.smartstudy.companion.model;

import java.util.UUID;

/** How the student's companion looks and talks. Defaults: "Nova", friendly, balanced length. */
public record CompanionSettings(
        UUID userId,
        String assistantName,
        String avatarPreset,
        String colorTheme,
        Personality personality,
        CommunicationStyle communicationStyle,
        String position,
        boolean visible) {

    public record CommunicationStyle(String length, String tone, boolean emoji) {
        public static CommunicationStyle defaults() {
            return new CommunicationStyle("BALANCED", "NEUTRAL", false);
        }
    }
}
