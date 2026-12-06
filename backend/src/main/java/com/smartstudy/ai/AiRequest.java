package com.smartstudy.ai;

import java.util.List;
import java.util.UUID;

/**
 * One call to a model. {@code tier} picks PRIMARY (tutoring, lessons, feedback) or FAST (classification, structuring).
 * {@code jsonMode} asks the model for a single JSON document.
 */
public record AiRequest(AiFeature feature, UUID userId, Tier tier, String system, List<Turn> turns, int maxTokens,
                        boolean jsonMode) {

    public enum Tier { PRIMARY, FAST }

    public enum Role { USER, ASSISTANT }

    public record Turn(Role role, String content) {}

    public static AiRequest of(AiFeature feature, UUID userId, Tier tier, String system, String user, int maxTokens, boolean json) {
        return new AiRequest(feature, userId, tier, system, List.of(new Turn(Role.USER, user)), maxTokens, json);
    }
}
