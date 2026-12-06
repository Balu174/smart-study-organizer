package com.smartstudy.ai;

import com.smartstudy.common.config.AiProperties;
import com.smartstudy.common.exception.AiBudgetExceededException;
import com.smartstudy.common.exception.AiUnavailableException;
import com.smartstudy.common.exception.RateLimitedException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Every AI call goes through here: per-user rate limit, daily token budgets (per user and global), one retry on
 * 429/5xx, usage logging, and — for structured answers — JSON parsing, Bean Validation and one repair attempt.
 * Callers get a friendly {@link AiUnavailableException} or {@link AiBudgetExceededException}; they never see a key.
 */
@Service
public class AiGateway {

    private static final Logger log = LoggerFactory.getLogger(AiGateway.class);

    private final AiProvider provider;
    private final AiProperties props;
    private final AiUsageRepository usage;
    private final JsonMapper mapper;
    private final Validator validator;
    private final Clock clock;
    private final Map<UUID, Deque<Instant>> recent = new ConcurrentHashMap<>();

    public AiGateway(AiProvider provider, AiProperties props, AiUsageRepository usage, JsonMapper mapper,
                     Validator validator, Clock clock) {
        this.provider = provider;
        this.props = props;
        this.usage = usage;
        this.mapper = mapper;
        this.validator = validator;
        this.clock = clock;
    }

    public boolean available() {
        return provider.isConfigured();
    }

    public String modelName(AiRequest.Tier tier) {
        return provider.model(tier);
    }

    public String providerName() {
        return provider.name();
    }

    public void requireAvailable() {
        if (!available()) {
            throw AiUnavailableException.notConfigured();
        }
    }

    public AiResponse complete(AiRequest request) {
        return run(request, () -> provider.complete(request));
    }

    public AiResponse stream(AiRequest request, Consumer<String> onText) {
        return run(request, () -> provider.stream(request, onText));
    }

    /** Structured output: the model must return JSON for {@code type}; one repair attempt, then AI_OUTPUT_INVALID. */
    public <T> T completeJson(AiRequest request, Class<T> type) {
        return completeJson(request, type, true);
    }

    /** {@code validate=false} skips Bean Validation (used when the student reviews and fixes the result anyway). */
    public <T> T completeJson(AiRequest request, Class<T> type, boolean validate) {
        return completeJson(request, type, validate, v -> { });
    }

    /** {@code check} may throw IllegalArgumentException for meaning-level problems; that also earns the one repair attempt. */
    public <T> T completeJson(AiRequest request, Class<T> type, boolean validate, java.util.function.Consumer<T> check) {
        AiResponse first = complete(request);
        String problem;
        try {
            return parse(first.text(), type, validate, check);
        } catch (JacksonException | IllegalArgumentException e) {
            problem = e.getMessage() == null ? "invalid JSON" : e.getMessage().split("\n")[0];
        }
        List<AiRequest.Turn> turns = new ArrayList<>(request.turns());
        turns.add(new AiRequest.Turn(AiRequest.Role.ASSISTANT, first.text()));
        turns.add(new AiRequest.Turn(AiRequest.Role.USER,
                "That was not valid. Problem: " + problem + "\nReturn valid JSON matching the schema, nothing else."));
        AiResponse second = complete(new AiRequest(request.feature(), request.userId(), request.tier(), request.system(),
                turns, request.maxTokens(), true));
        try {
            return parse(second.text(), type, validate, check);
        } catch (JacksonException | IllegalArgumentException e) {
            throw new AiUnavailableException("AI_OUTPUT_INVALID",
                    "The AI answer could not be understood. You can continue without it.");
        }
    }

    <T> T parse(String text, Class<T> type, boolean validate, java.util.function.Consumer<T> check) {
        String json = stripFences(text);
        T value = mapper.readValue(json, type);
        if (value == null) {
            throw new IllegalArgumentException("empty answer");
        }
        var violations = validate ? validator.validate(value) : java.util.Set.<ConstraintViolation<T>>of();
        if (!violations.isEmpty()) {
            ConstraintViolation<T> v = violations.iterator().next();
            throw new IllegalArgumentException(v.getPropertyPath() + " " + v.getMessage());
        }
        check.accept(value);
        return value;
    }

    /** Models sometimes wrap JSON in ``` fences or add a sentence; keep the outermost {...} or [...]. */
    static String stripFences(String text) {
        String t = text == null ? "" : text.trim();
        int obj = t.indexOf('{');
        int arr = t.indexOf('[');
        int start = obj < 0 ? arr : arr < 0 ? obj : Math.min(obj, arr);
        int end = Math.max(t.lastIndexOf('}'), t.lastIndexOf(']'));
        return start >= 0 && end > start ? t.substring(start, end + 1) : t;
    }

    private AiResponse run(AiRequest request, java.util.function.Supplier<AiResponse> call) {
        requireAvailable();
        checkRate(request.userId());
        checkBudget(request.userId());
        long start = System.nanoTime();
        try {
            AiResponse res;
            try {
                res = call.get();
            } catch (HttpProviderSupport.RetryableAiException e) {
                pause();
                res = call.get();
            }
            record(request, res, start, true, null);
            return res;
        } catch (AiUnavailableException e) {
            record(request, new AiResponse("", 0, 0, provider.model(request.tier())), start, false, e.getCode());
            throw e;
        } catch (RuntimeException e) {
            log.error("AI call failed", e);
            record(request, new AiResponse("", 0, 0, provider.model(request.tier())), start, false, "AI_PROVIDER_ERROR");
            throw new AiUnavailableException("AI_PROVIDER_ERROR", "The AI service had a problem. Please try again.", e);
        }
    }

    protected void pause() {
        try {
            Thread.sleep(800);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void checkRate(UUID userId) {
        if (userId == null || props.requestsPerMinute() <= 0) {
            return;
        }
        Instant now = clock.instant();
        Deque<Instant> q = recent.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst().isBefore(now.minusSeconds(60))) {
                q.pollFirst();
            }
            if (q.size() >= props.requestsPerMinute()) {
                throw new RateLimitedException("AI_RATE_LIMITED", "You're asking quite fast. Wait a moment and try again.");
            }
            q.addLast(now);
        }
    }

    private void checkBudget(UUID userId) {
        LocalDate day = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        if (usage.tokensUsed(AiUsageRepository.GLOBAL, day) >= props.globalDailyTokenLimit()
                || userId != null && usage.tokensUsed(userId, day) >= props.dailyTokenLimitPerUser()) {
            throw new AiBudgetExceededException();
        }
    }

    private void record(AiRequest r, AiResponse res, long startNanos, boolean ok, String error) {
        try {
            int ms = (int) ((System.nanoTime() - startNanos) / 1_000_000);
            double cost = res.inputTokens() * props.costPerMillionInputUsd() / 1e6
                    + res.outputTokens() * props.costPerMillionOutputUsd() / 1e6;
            usage.log(r.userId(), r.feature(), provider.name(), res.model(), res.inputTokens(), res.outputTokens(), cost, ms, ok, error);
            if (ok) {
                usage.addUsage(r.userId(), LocalDate.now(clock.withZone(ZoneOffset.UTC)), (long) res.inputTokens() + res.outputTokens());
            }
        } catch (RuntimeException e) {
            log.warn("Could not write the AI usage log", e);
        }
    }
}
