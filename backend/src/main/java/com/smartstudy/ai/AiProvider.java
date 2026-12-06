package com.smartstudy.ai;

import java.util.function.Consumer;

/**
 * A model vendor behind one small interface. Implementations: Anthropic, OpenAI-compatible, Disabled (and a canned
 * stub that exists only in the test profile).
 */
public interface AiProvider {

    boolean isConfigured();

    String name();

    /** The model id for a tier (empty when not configured). */
    String model(AiRequest.Tier tier);

    AiResponse complete(AiRequest request);

    /** Streams text pieces to {@code onText} and returns the complete answer. */
    AiResponse stream(AiRequest request, Consumer<String> onText);
}
