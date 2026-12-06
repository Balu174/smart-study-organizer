package com.smartstudy.practice.eval;

import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** Everything an evaluator may know about a question. {@code marks} is the maximum score (1 when the question has none). */
public record QuestionSpec(UUID id, String type, double marks, boolean application, JsonNode options, JsonNode answerKey,
                           JsonNode rubric, String modelAnswer, String explanation, JsonNode hints, JsonNode codeSpec) {

    public JsonNode key() {
        return answerKey == null ? tools.jackson.databind.node.MissingNode.getInstance() : answerKey;
    }
}
