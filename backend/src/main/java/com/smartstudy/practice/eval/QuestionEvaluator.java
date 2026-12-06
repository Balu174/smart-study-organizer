package com.smartstudy.practice.eval;

import tools.jackson.databind.JsonNode;

/** Strategy: grades one answer type deterministically. The answer is {@code response}, shaped per question type. */
public interface QuestionEvaluator {

    boolean supports(String questionType);

    Evaluation evaluate(QuestionSpec question, JsonNode response);
}
