package com.smartstudy.practice.eval;

import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * CODE questions. The score is the share of tests that passed when a code runner executed them
 * ({@code response.passed / response.total}), otherwise the share of self-check items the student ticked. The caller
 * records which of the two was used, because "not executed" must always be visible.
 */
public class CodeEvaluator implements QuestionEvaluator {

    @Override public boolean supports(String t) { return "CODE".equals(t); }

    @Override
    public Evaluation evaluate(QuestionSpec q, JsonNode response) {
        if (response.has("total") && response.path("total").asInt(0) > 0) {
            int passed = response.path("passed").asInt(0);
            int total = response.path("total").asInt(0);
            double score = q.marks() * Math.min(passed, total) / total;
            return Evaluation.of(score, q.marks(), passed == total ? "All tests passed." : passed + " of " + total + " tests passed.", "APPLICATION")
                    .withDetail(Map.of("executed", true, "passed", passed, "total", total));
        }
        JsonNode items = q.codeSpec() == null ? null : q.codeSpec().path("selfCheck");
        if (items == null || !items.isArray() || items.isEmpty()) {
            return Evaluation.of(0, q.marks(), "Nothing to check this answer against yet.", "UNKNOWN");
        }
        int ticked = 0;
        for (JsonNode item : items) {
            for (JsonNode t : response.path("selfChecked")) {
                if (item.path("id").asString("").equals(t.asString(""))) {
                    ticked++;
                }
            }
        }
        double score = q.marks() * ticked / items.size();
        return Evaluation.of(score, q.marks(), ticked == items.size() ? "You checked every item (your own check — the code was not run)."
                : ticked + " of " + items.size() + " self-check items ticked (the code was not run).", "APPLICATION")
                .withDetail(Map.of("executed", false, "ticked", ticked, "total", items.size()));
    }
}
