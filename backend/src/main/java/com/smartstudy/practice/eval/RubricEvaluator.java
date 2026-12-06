package com.smartstudy.practice.eval;

import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Written answers (SHORT_ANSWER, LONG_ANSWER). The score comes from per-criterion scores — typed in by the student
 * (self-evaluation) or proposed by the AI. Java checks every score lies between 0 and that criterion's marks,
 * clamps it, and sums them, so the total can never exceed the question's marks.
 */
public class RubricEvaluator implements QuestionEvaluator {

    @Override public boolean supports(String t) { return "SHORT_ANSWER".equals(t) || "LONG_ANSWER".equals(t); }

    /** Sum of the criteria's marks (the question total the rubric must add up to). */
    public static double rubricTotal(JsonNode rubric) {
        double sum = 0;
        for (JsonNode c : rubric.path("criteria")) {
            sum += c.path("marks").asDouble(0);
        }
        return sum;
    }

    @Override
    public Evaluation evaluate(QuestionSpec q, JsonNode response) {
        JsonNode criteria = q.rubric() == null ? null : q.rubric().path("criteria");
        if (criteria == null || !criteria.isArray() || criteria.isEmpty()) {
            double self = response.path("selfScore").asDouble(Double.NaN);
            if (Double.isNaN(self)) {
                return Evaluation.of(0, q.marks(), "Score your answer against the model answer.", "UNKNOWN");
            }
            double s = Math.max(0, Math.min(q.marks(), self));
            return Evaluation.of(s, q.marks(), s >= q.marks() ? "Full marks by your own check." : "Compare with the model answer to see what to add.", "NEEDS_PRACTICE");
        }
        double total = rubricTotal(q.rubric());
        JsonNode scores = response.path("criterionScores");
        double sum = 0;
        Map<String, Object> detail = new LinkedHashMap<>();
        for (JsonNode c : criteria) {
            String id = c.path("id").asString("");
            double max = c.path("marks").asDouble(0);
            double given = scores.path(id).asDouble(0);
            double clamped = Math.max(0, Math.min(max, given));
            sum += clamped;
            detail.put(id, clamped);
        }
        double scaled = total <= 0 ? 0 : sum * q.marks() / total;
        boolean full = scaled >= q.marks() - 1e-9;
        return Evaluation.of(scaled, q.marks(), full ? "You covered every point." : "Some points are missing — see the rubric.",
                q.application() ? "APPLICATION" : "NEEDS_PRACTICE").withDetail(detail);
    }
}
