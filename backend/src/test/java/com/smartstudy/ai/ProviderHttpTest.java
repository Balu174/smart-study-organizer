package com.smartstudy.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartstudy.common.config.AiProperties;
import com.smartstudy.common.exception.AppException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * The real HTTP providers against a tiny local HTTP server (no AI key, no internet): request shape and headers,
 * response parsing, and error mapping — including a slow server → AI_TIMEOUT (found in Phase 7: it used to be reported
 * as AI_PROVIDER_ERROR). This is not a live-provider test; it checks our side of the contract.
 */
class ProviderHttpTest {

    HttpServer server;
    final AtomicReference<String> reply = new AtomicReference<>("{}");
    final AtomicReference<Integer> status = new AtomicReference<>(200);
    final AtomicReference<Integer> delayMs = new AtomicReference<>(0);
    final AtomicReference<String> seenPath = new AtomicReference<>();
    final AtomicReference<String> seenAuth = new AtomicReference<>();
    final AtomicReference<String> seenBody = new AtomicReference<>();

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            seenPath.set(ex.getRequestURI().getPath());
            String auth = ex.getRequestHeaders().getFirst("x-api-key");
            seenAuth.set(auth != null ? "x-api-key " + auth + " / " + ex.getRequestHeaders().getFirst("anthropic-version")
                    : ex.getRequestHeaders().getFirst("Authorization"));
            seenBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(delayMs.get());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] out = reply.get().getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status.get(), out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    AiProperties props(String provider, int timeoutSeconds) {
        String base = "http://127.0.0.1:" + server.getAddress().getPort() + ("openai".equals(provider) ? "/v1" : "");
        return new AiProperties(provider, "test-key", base, "model-primary", "model-fast", timeoutSeconds, 60000, 2000000, 20, 3.0, 15.0);
    }

    AiRequest request() {
        return AiRequest.of(AiFeature.TUTOR_CHAT, UUID.randomUUID(), AiRequest.Tier.FAST, "You are a tutor.", "Hello", 100, false);
    }

    @Test
    void anthropicRequestAndResponse() {
        reply.set("""
                {"content":[{"type":"text","text":"Hi "},{"type":"text","text":"there"}],"usage":{"input_tokens":12,"output_tokens":3}}""");
        AiResponse r = new AnthropicProvider(props("anthropic", 5), JsonMapper.builder().build()).complete(request());
        assertThat(r.text()).isEqualTo("Hi there");
        assertThat(r.inputTokens()).isEqualTo(12);
        assertThat(r.outputTokens()).isEqualTo(3);
        assertThat(r.model()).isEqualTo("model-fast");
        assertThat(seenPath.get()).isEqualTo("/v1/messages");
        assertThat(seenAuth.get()).isEqualTo("x-api-key test-key / 2023-06-01");
        assertThat(seenBody.get()).contains("\"model\":\"model-fast\"").contains("\"system\":\"You are a tutor.\"").contains("Hello");
    }

    @Test
    void openAiCompatibleRequestAndResponse() {
        reply.set("""
                {"choices":[{"message":{"role":"assistant","content":"Hi there"}}],"usage":{"prompt_tokens":9,"completion_tokens":2}}""");
        AiResponse r = new OpenAiCompatibleProvider(props("openai", 5), JsonMapper.builder().build()).complete(request());
        assertThat(r.text()).isEqualTo("Hi there");
        assertThat(r.inputTokens()).isEqualTo(9);
        assertThat(r.outputTokens()).isEqualTo(2);
        assertThat(seenPath.get()).isEqualTo("/v1/chat/completions");
        assertThat(seenAuth.get()).isEqualTo("Bearer test-key");
    }

    @Test
    void aSlowProviderIsReportedAsATimeout() {
        delayMs.set(2500);
        AnthropicProvider p = new AnthropicProvider(props("anthropic", 1), JsonMapper.builder().build());
        assertThatThrownBy(() -> p.complete(request()))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getCode()).isEqualTo("AI_TIMEOUT"));
    }

    @Test
    void aRejectedKeyIsAProviderErrorThatMentionsTheSettings() {
        status.set(401);
        reply.set("{\"error\":{\"message\":\"invalid x-api-key\"}}");
        AnthropicProvider p = new AnthropicProvider(props("anthropic", 5), JsonMapper.builder().build());
        assertThatThrownBy(() -> p.complete(request()))
                .isInstanceOfSatisfying(AppException.class, e -> {
                    assertThat(e.getCode()).isEqualTo("AI_PROVIDER_ERROR");
                    assertThat(e.getMessage()).contains("HTTP 401").doesNotContain("test-key");
                });
    }
}
