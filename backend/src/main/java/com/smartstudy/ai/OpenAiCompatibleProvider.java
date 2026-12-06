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

/** OpenAI-style Chat Completions; {@code AI_BASE_URL} lets it talk to any compatible server. */
public class OpenAiCompatibleProvider extends HttpProviderSupport {

    private static final String DEFAULT_URL = "https://api.openai.com/v1";

    public OpenAiCompatibleProvider(AiProperties props, JsonMapper mapper) {
        super(props, mapper);
    }

    @Override public String name() { return "openai"; }

    private String url() {
        String base = props.baseUrl() == null || props.baseUrl().isBlank() ? DEFAULT_URL : props.baseUrl().replaceAll("/+$", "");
        return base + "/chat/completions";
    }

    @Override
    protected HttpRequest.Builder authorize(HttpRequest.Builder b) {
        return b.header("Authorization", "Bearer " + props.apiKey());
    }

    private String body(AiRequest r, boolean stream) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("model", model(r.tier()));
        m.put("max_tokens", r.maxTokens());
        List<Map<String, String>> msgs = new ArrayList<>();
        msgs.add(Map.of("role", "system", "content", r.system()));
        for (AiRequest.Turn t : r.turns()) {
            msgs.add(Map.of("role", t.role().name().toLowerCase(), "content", t.content()));
        }
        m.put("messages", msgs);
        if (r.jsonMode()) {
            m.put("response_format", Map.of("type", "json_object"));
        }
        if (stream) {
            m.put("stream", true);
            m.put("stream_options", Map.of("include_usage", true));
        }
        return mapper.writeValueAsString(m);
    }

    @Override
    public AiResponse complete(AiRequest r) {
        JsonNode j = send(build(url(), body(r, false)));
        return new AiResponse(j.path("choices").path(0).path("message").path("content").asString(""),
                j.path("usage").path("prompt_tokens").asInt(0), j.path("usage").path("completion_tokens").asInt(0), model(r.tier()));
    }

    @Override
    public AiResponse stream(AiRequest r, Consumer<String> onText) {
        StringBuilder all = new StringBuilder();
        int[] tokens = new int[2];
        sendStreaming(build(url(), body(r, true)), data -> {
            if ("[DONE]".equals(data)) {
                return;
            }
            JsonNode j = mapper.readTree(data);
            String piece = j.path("choices").path(0).path("delta").path("content").asString("");
            if (!piece.isEmpty()) {
                all.append(piece);
                onText.accept(piece);
            }
            if (j.hasNonNull("usage")) {
                tokens[0] = j.path("usage").path("prompt_tokens").asInt(0);
                tokens[1] = j.path("usage").path("completion_tokens").asInt(0);
            }
        });
        return new AiResponse(all.toString(), tokens[0], tokens[1], model(r.tier()));
    }
}
