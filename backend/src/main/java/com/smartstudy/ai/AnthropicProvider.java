package com.smartstudy.ai;

import com.smartstudy.common.config.AiProperties;
import java.net.http.HttpRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Anthropic Messages API over {@code java.net.http}. */
public class AnthropicProvider extends HttpProviderSupport {

    private static final String DEFAULT_URL = "https://api.anthropic.com";

    public AnthropicProvider(AiProperties props, JsonMapper mapper) {
        super(props, mapper);
    }

    @Override public String name() { return "anthropic"; }

    private String url() {
        String base = props.baseUrl() == null || props.baseUrl().isBlank() ? DEFAULT_URL : props.baseUrl().replaceAll("/+$", "");
        return base + "/v1/messages";
    }

    @Override
    protected HttpRequest.Builder authorize(HttpRequest.Builder b) {
        return b.header("x-api-key", props.apiKey()).header("anthropic-version", "2023-06-01");
    }

    private String body(AiRequest r, boolean stream) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("model", model(r.tier()));
        m.put("max_tokens", r.maxTokens());
        String system = r.system() + (r.jsonMode() ? "\n\nReply with one JSON document only, no prose and no code fences." : "");
        m.put("system", system);
        List<Map<String, String>> msgs = new ArrayList<>();
        for (AiRequest.Turn t : r.turns()) {
            msgs.add(Map.of("role", t.role().name().toLowerCase(), "content", t.content()));
        }
        m.put("messages", msgs);
        if (stream) {
            m.put("stream", true);
        }
        return mapper.writeValueAsString(m);
    }

    @Override
    public AiResponse complete(AiRequest r) {
        JsonNode j = send(build(url(), body(r, false)));
        StringBuilder text = new StringBuilder();
        for (JsonNode block : j.path("content")) {
            if ("text".equals(block.path("type").asString())) {
                text.append(block.path("text").asString());
            }
        }
        return new AiResponse(text.toString(), j.path("usage").path("input_tokens").asInt(0),
                j.path("usage").path("output_tokens").asInt(0), model(r.tier()));
    }

    @Override
    public AiResponse stream(AiRequest r, Consumer<String> onText) {
        StringBuilder all = new StringBuilder();
        int[] tokens = new int[2];
        sendStreaming(build(url(), body(r, true)), data -> {
            JsonNode j = mapper.readTree(data);
            switch (j.path("type").asString("")) {
                case "message_start" -> tokens[0] = j.path("message").path("usage").path("input_tokens").asInt(0);
                case "content_block_delta" -> {
                    String piece = j.path("delta").path("text").asString("");
                    if (!piece.isEmpty()) {
                        all.append(piece);
                        onText.accept(piece);
                    }
                }
                case "message_delta" -> tokens[1] = j.path("usage").path("output_tokens").asInt(0);
                default -> { }
            }
        });
        return new AiResponse(all.toString(), tokens[0], tokens[1], model(r.tier()));
    }
}
