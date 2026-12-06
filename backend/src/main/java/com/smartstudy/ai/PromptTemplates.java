package com.smartstudy.ai;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Loads {@code resources/prompts/<name>.md} (first line holds the prompt_version) and fills {{placeholders}}. */
@Component
public class PromptTemplates {

    private static final Pattern VERSION = Pattern.compile("<!--\\s*prompt_version:\\s*(\\S+)\\s*-->");
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public String render(String name, Map<String, String> values) {
        String out = body(name);
        for (Map.Entry<String, String> e : values.entrySet()) {
            out = out.replace("{{" + e.getKey() + "}}", e.getValue() == null ? "" : e.getValue());
        }
        return out;
    }

    public String version(String name) {
        Matcher m = VERSION.matcher(raw(name));
        return m.find() ? m.group(1) : "0";
    }

    private String body(String name) {
        return VERSION.matcher(raw(name)).replaceFirst("").strip();
    }

    private String raw(String name) {
        return cache.computeIfAbsent(name, n -> {
            try (InputStream in = getClass().getResourceAsStream("/prompts/" + n + ".md")) {
                if (in == null) {
                    throw new IllegalStateException("Missing prompt template " + n);
                }
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read prompt template " + n, e);
            }
        });
    }
}
