package com.smartstudy.ai;

import com.smartstudy.common.config.AiProperties;
import com.smartstudy.common.exception.AiUnavailableException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Shared plumbing for the two HTTP providers: timeouts, error mapping, server-sent-event reading. */
abstract class HttpProviderSupport implements AiProvider {

    protected final AiProperties props;
    protected final JsonMapper mapper;
    private final HttpClient client;

    HttpProviderSupport(AiProperties props, JsonMapper mapper) {
        this.props = props;
        this.mapper = mapper;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Override public boolean isConfigured() { return props.isConfigured(); }

    @Override
    public String model(AiRequest.Tier tier) {
        return tier == AiRequest.Tier.FAST ? props.modelFast() : props.modelPrimary();
    }

    protected abstract HttpRequest.Builder authorize(HttpRequest.Builder b);

    protected HttpRequest build(String url, String body) {
        return authorize(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(props.timeoutSeconds()))
                .header("Content-Type", "application/json"))
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
    }

    /** Sends the request and returns the JSON body; 429/5xx become retryable errors, others provider errors. */
    protected JsonNode send(HttpRequest request) {
        try {
            HttpResponse<String> res = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(res.statusCode());
            return mapper.readTree(res.body());
        } catch (java.net.http.HttpTimeoutException e) {
            throw new AiUnavailableException("AI_TIMEOUT", "The AI took too long to answer. Please try again in a moment.", e);
        } catch (IOException e) {
            throw new AiUnavailableException("AI_PROVIDER_ERROR", "The AI service could not be reached. Please try again.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiUnavailableException("AI_PROVIDER_ERROR", "The AI request was interrupted.", e);
        }
    }

    /** Sends the request and calls {@code onLine} with the payload of each {@code data:} line. */
    protected void sendStreaming(HttpRequest request, Consumer<String> onData) {
        try {
            HttpResponse<java.io.InputStream> res = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            check(res.statusCode());
            try (BufferedReader r = new BufferedReader(new InputStreamReader(res.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.startsWith("data:")) {
                        onData.accept(line.substring(5).trim());
                    }
                }
            }
        } catch (java.net.http.HttpTimeoutException e) {
            throw new AiUnavailableException("AI_TIMEOUT", "The AI took too long to answer. Please try again in a moment.", e);
        } catch (IOException e) {
            throw new AiUnavailableException("AI_PROVIDER_ERROR", "The AI service could not be reached. Please try again.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiUnavailableException("AI_PROVIDER_ERROR", "The AI request was interrupted.", e);
        }
    }

    private static void check(int status) {
        if (status == 429 || status >= 500) {
            throw new RetryableAiException(status);
        }
        if (status >= 400) {
            throw new AiUnavailableException("AI_PROVIDER_ERROR", "The AI service refused the request (HTTP " + status
                    + "). Check the key and model names in your settings.");
        }
    }

    /** 429 or 5xx: the gateway retries once after a short pause. */
    static class RetryableAiException extends AiUnavailableException {
        RetryableAiException(int status) {
            super("AI_PROVIDER_ERROR", "The AI service is busy right now (HTTP " + status + "). Please try again in a moment.");
        }
    }
}
