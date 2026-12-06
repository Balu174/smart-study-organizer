package com.smartstudy.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Deterministic provider for tests ONLY (lives in src/test, active only in the test profile with ai.provider=stub).
 * A test sets {@link #responder}; every request is recorded in {@link #requests}.
 */
@Component
@Primary
@Profile("test")
@ConditionalOnProperty(name = "ai.provider", havingValue = "stub")
public class StubAiProvider implements AiProvider {

    public static final List<AiRequest> requests = new ArrayList<>();
    public static volatile Function<AiRequest, String> responder = r -> "Stub answer.";
    public static volatile int failuresBeforeSuccess = 0;

    public static void reset() {
        requests.clear();
        responder = r -> "Stub answer.";
        failuresBeforeSuccess = 0;
    }

    @Override public boolean isConfigured() { return true; }

    @Override public String name() { return "stub"; }

    @Override public String model(AiRequest.Tier tier) { return tier == AiRequest.Tier.FAST ? "stub-fast" : "stub-primary"; }

    @Override
    public AiResponse complete(AiRequest request) {
        synchronized (requests) {
            requests.add(request);
        }
        if (failuresBeforeSuccess > 0) {
            failuresBeforeSuccess--;
            throw new HttpProviderSupport.RetryableAiException(503);
        }
        String text = responder.apply(request);
        return new AiResponse(text, request.system().length() / 4 + 10, text.length() / 4 + 1, model(request.tier()));
    }

    @Override
    public AiResponse stream(AiRequest request, Consumer<String> onText) {
        AiResponse r = complete(request);
        for (int i = 0; i < r.text().length(); i += 7) {
            onText.accept(r.text().substring(i, Math.min(r.text().length(), i + 7)));
        }
        return r;
    }
}
