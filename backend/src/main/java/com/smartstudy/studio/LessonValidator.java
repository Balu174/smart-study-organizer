package com.smartstudy.studio;

import java.util.Set;
import tools.jackson.databind.JsonNode;

/** Checks lesson JSON (curated or AI) before it is stored: known block types, required fields, sane sizes. */
public final class LessonValidator {

    public static final Set<String> TYPES = Set.of("HOOK", "EXPLANATION", "ANALOGY", "VISUAL", "WORKED_EXAMPLE", "CHECK_QUESTION",
            "TRY_IT", "COMMON_MISTAKES", "REAL_WORLD", "SUMMARY", "EXPLORE_MORE");
    public static final int MAX_BLOCKS = 18;
    static final int MAX_TEXT = 8000;

    private LessonValidator() {}

    /** @throws IllegalArgumentException with a message the AI repair prompt can use. */
    public static void validate(JsonNode content) {
        JsonNode blocks = content == null ? null : content.path("blocks");
        if (blocks == null || !blocks.isArray() || blocks.size() < 3 || blocks.size() > MAX_BLOCKS) {
            throw new IllegalArgumentException("blocks must be an array of 3 to " + MAX_BLOCKS + " items");
        }
        boolean explanation = false;
        int i = 0;
        for (JsonNode b : blocks) {
            String type = b.path("type").asString("");
            String at = "blocks[" + i + "] (" + type + ")";
            if (!TYPES.contains(type)) {
                throw new IllegalArgumentException(at + ": unknown block type");
            }
            switch (type) {
                case "HOOK", "ANALOGY", "REAL_WORLD" -> text(b, "text", at);
                case "EXPLANATION" -> {
                    text(b, "markdown", at);
                    explanation = true;
                }
                case "VISUAL" -> {
                    String kind = b.path("kind").asString("");
                    if (kind.equals("MERMAID")) {
                        text(b, "source", at);
                    } else if (kind.equals("TABLE") || kind.equals("LEDGER")) {
                        if (!b.path("headers").isArray() || !b.path("rows").isArray() || b.path("rows").isEmpty()) {
                            throw new IllegalArgumentException(at + ": a table needs headers and rows");
                        }
                    } else {
                        throw new IllegalArgumentException(at + ": kind must be MERMAID, TABLE or LEDGER");
                    }
                }
                case "WORKED_EXAMPLE" -> {
                    if (!b.path("steps").isArray() || b.path("steps").isEmpty()) {
                        throw new IllegalArgumentException(at + ": steps are required");
                    }
                    for (JsonNode s : b.path("steps")) {
                        text(s, "text", at + " step");
                    }
                }
                case "CHECK_QUESTION" -> {
                    if (!b.has("questionId") && !b.has("questionKey") && !b.has("question")) {
                        throw new IllegalArgumentException(at + ": needs a question");
                    }
                }
                case "TRY_IT" -> text(b, "prompt", at);
                case "COMMON_MISTAKES" -> list(b, "items", at);
                case "SUMMARY" -> list(b, "points", at);
                case "EXPLORE_MORE" -> {
                    if (!b.path("items").isArray()) {
                        throw new IllegalArgumentException(at + ": items are required");
                    }
                }
                default -> { }
            }
            i++;
        }
        if (!explanation) {
            throw new IllegalArgumentException("a lesson needs at least one EXPLANATION block");
        }
    }

    private static void text(JsonNode n, String field, String at) {
        String t = n.path(field).asString("");
        if (t.isBlank() || t.length() > MAX_TEXT) {
            throw new IllegalArgumentException(at + ": " + field + " is missing or too long");
        }
    }

    private static void list(JsonNode n, String field, String at) {
        JsonNode l = n.path(field);
        if (!l.isArray() || l.isEmpty()) {
            throw new IllegalArgumentException(at + ": " + field + " must be a non-empty list");
        }
    }
}
