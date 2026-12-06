package com.smartstudy.ai;

import com.smartstudy.common.exception.AiUnavailableException;
import java.util.function.Consumer;

/** Active when no key is configured. Never returns text: every call says "not configured". */
public class DisabledAiProvider implements AiProvider {

    @Override public boolean isConfigured() { return false; }

    @Override public String name() { return "none"; }

    @Override public String model(AiRequest.Tier tier) { return ""; }

    @Override public AiResponse complete(AiRequest request) { throw AiUnavailableException.notConfigured(); }

    @Override public AiResponse stream(AiRequest request, Consumer<String> onText) { throw AiUnavailableException.notConfigured(); }
}
