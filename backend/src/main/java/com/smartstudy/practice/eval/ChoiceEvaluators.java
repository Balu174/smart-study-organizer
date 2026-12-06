package com.smartstudy.practice.eval;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/** MCQ, MULTI_SELECT and TRUE_FALSE. */
public final class ChoiceEvaluators {

    private ChoiceEvaluators() {}

    static Set<String> strings(JsonNode node) {
        Set<String> out = new LinkedHashSet<>();
        if (node == null || node.isMissingNode() || node.isNull()) {
            return out;
        }
        if (node.isArray()) {
            node.forEach(n -> out.add(n.asString("").trim()));
        } else {
            out.add(node.asString("").trim());
        }
        out.remove("");
        return out;
    }

    /** Looks up the misconception note an option carries ("why this is a common wrong choice"). */
    static String misconception(QuestionSpec q, String optionId) {
        if (q.options() != null && q.options().isArray()) {
            for (JsonNode o : q.options()) {
                if (optionId.equals(o.path("id").asString(""))) {
                    return o.path("misconception").asString(null);
                }
            }
        }
        return null;
    }

    public static class Mcq implements QuestionEvaluator {
        @Override public boolean supports(String t) { return "MCQ".equals(t); }

        @Override
        public Evaluation evaluate(QuestionSpec q, JsonNode response) {
            Set<String> correct = strings(q.key().path("correct"));
            Set<String> chosen = strings(response.path("selected"));
            if (chosen.size() != 1) {
                return Evaluation.of(0, q.marks(), "Choose one answer.", "UNKNOWN");
            }
            String pick = chosen.iterator().next();
            if (correct.contains(pick)) {
                return Evaluation.of(q.marks(), q.marks(), "Correct.", "NONE");
            }
            String note = misconception(q, pick);
            Evaluation e = Evaluation.of(0, q.marks(), note != null ? note : "Not quite.", note != null ? "CONCEPTUAL" : defaultCategory(q));
            return e;
        }
    }

    static String defaultCategory(QuestionSpec q) {
        return q.application() ? "APPLICATION" : "NEEDS_PRACTICE";
    }

    public static class MultiSelect implements QuestionEvaluator {
        @Override public boolean supports(String t) { return "MULTI_SELECT".equals(t); }

        @Override
        public Evaluation evaluate(QuestionSpec q, JsonNode response) {
            Set<String> correct = strings(q.key().path("correct"));
            Set<String> chosen = strings(response.path("selected"));
            if (chosen.isEmpty() || correct.isEmpty()) {
                return Evaluation.of(0, q.marks(), "Select every answer that applies.", "UNKNOWN");
            }
            Set<String> right = new HashSet<>(chosen);
            right.retainAll(correct);
            int wrong = chosen.size() - right.size();
            if (right.size() == correct.size() && wrong == 0) {
                return Evaluation.of(q.marks(), q.marks(), "Correct — you found every one.", "NONE");
            }
            boolean partial = q.key().path("partialCredit").asBoolean(false);
            double fraction = partial ? Math.max(0, (right.size() - wrong) / (double) correct.size()) : 0;
            String why = right.size() < correct.size() ? "You missed " + (correct.size() - right.size()) + " correct choice(s)" : "";
            if (wrong > 0) {
                why += (why.isEmpty() ? "" : " and ") + "picked " + wrong + " that do(es) not apply";
            }
            return Evaluation.of(q.marks() * fraction, q.marks(), why + ".", defaultCategory(q));
        }
    }

    public static class TrueFalse implements QuestionEvaluator {
        @Override public boolean supports(String t) { return "TRUE_FALSE".equals(t); }

        @Override
        public Evaluation evaluate(QuestionSpec q, JsonNode response) {
            Boolean expected = bool(q.key().path("correct"));
            Boolean given = bool(response.path("selected"));
            if (given == null || expected == null) {
                return Evaluation.of(0, q.marks(), "Choose true or false.", "UNKNOWN");
            }
            return given.equals(expected) ? Evaluation.of(q.marks(), q.marks(), "Correct.", "NONE")
                    : Evaluation.of(0, q.marks(), "The statement is " + (expected ? "true" : "false") + ".", defaultCategory(q));
        }

        static Boolean bool(JsonNode n) {
            if (n == null || n.isMissingNode() || n.isNull()) {
                return null;
            }
            if (n.isArray()) {
                return n.size() == 1 ? bool(n.get(0)) : null;
            }
            if (n.isBoolean()) {
                return n.asBoolean();
            }
            String s = n.asString("").trim().toLowerCase();
            return s.equals("true") ? Boolean.TRUE : s.equals("false") ? Boolean.FALSE : null;
        }
    }
}
