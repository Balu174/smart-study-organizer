package com.smartstudy.practice.code;

import com.smartstudy.common.exception.AiUnavailableException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Judge0 (self-hosted or hosted) over its REST API: one synchronous submission per run, with CPU, wall-time and memory limits. */
public class Judge0CodeRunner implements CodeRunner {

    /** Judge0 CE language ids. */
    static final Map<String, Integer> LANGUAGES = Map.of("python", 71, "javascript", 63, "java", 62, "c", 50, "cpp", 54);
    static final int MAX_SOURCE = 20_000;

    private final String baseUrl;
    private final String apiKey;
    private final JsonMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public Judge0CodeRunner(String baseUrl, String apiKey, JsonMapper mapper) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.apiKey = apiKey;
        this.mapper = mapper;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public Result run(String language, String source, String stdin) {
        Integer id = LANGUAGES.get(language == null ? "python" : language.toLowerCase());
        if (id == null) {
            throw new IllegalArgumentException("Language not supported by the code runner: " + language);
        }
        if (source == null || source.length() > MAX_SOURCE) {
            throw new IllegalArgumentException("The code is empty or longer than " + MAX_SOURCE + " characters.");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("source_code", source);
        body.put("language_id", id);
        body.put("stdin", stdin == null ? "" : stdin);
        body.put("cpu_time_limit", 5);
        body.put("wall_time_limit", 10);
        body.put("memory_limit", 128_000);
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + "/submissions?base64_encoded=false&wait=true"))
                    .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
            if (apiKey != null && !apiKey.isBlank()) {
                b.header("X-Auth-Token", apiKey);
            }
            HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() / 100 != 2) {
                throw new AiUnavailableException("CODE_RUNNER_ERROR", "The code runner answered with an error (" + r.statusCode() + "). Please try again later.");
            }
            JsonNode n = mapper.readTree(r.body());
            int status = n.path("status").path("id").asInt(0);
            double time = n.path("time").asDouble(0);
            return new Result(n.path("stdout").asString(""), n.path("stderr").asString("") + n.path("compile_output").asString(""),
                    n.path("status").path("description").asString("Unknown"), time, status == 3);
        } catch (java.io.IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new AiUnavailableException("CODE_RUNNER_ERROR", "The code runner could not be reached. Please try again later.", e);
        }
    }
}
