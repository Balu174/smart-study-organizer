package com.smartstudy.practice.eval;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** FILL_BLANK, NUMERICAL and ORDERING. */
public final class TextEvaluators {

    private TextEvaluators() {}

    /** Lower case, collapsed spaces, no surrounding quotes or trailing full stop. */
    public static String normalise(String s) {
        if (s == null) {
            return "";
        }
        String t = s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        t = t.replaceAll("^[\"'`]+|[\"'`]+$", "").replaceAll("[.;]+$", "").trim();
        return t;
    }

    public static class FillBlank implements QuestionEvaluator {
        @Override public boolean supports(String t) { return "FILL_BLANK".equals(t); }

        @Override
        public Evaluation evaluate(QuestionSpec q, JsonNode response) {
            JsonNode accepted = q.key().path("accepted");   // [[alternatives of blank 1], [alternatives of blank 2], …]
            if (!accepted.isArray() || accepted.isEmpty()) {
                return Evaluation.of(0, q.marks(), "This question has no answer key.", "UNKNOWN");
            }
            JsonNode given = response.path("blanks");
            int right = 0;
            List<Boolean> each = new ArrayList<>();
            for (int i = 0; i < accepted.size(); i++) {
                String answer = normalise(given.isArray() && i < given.size() ? given.get(i).asString("") : "");
                boolean ok = false;
                for (JsonNode alt : accepted.get(i)) {
                    if (normalise(alt.asString("")).equals(answer) && !answer.isEmpty()) {
                        ok = true;
                    }
                }
                each.add(ok);
                right += ok ? 1 : 0;
            }
            double score = q.marks() * right / accepted.size();
            String fb = right == accepted.size() ? "Correct." : right == 0 ? "Not quite." : right + " of " + accepted.size() + " blanks are right.";
            return Evaluation.of(score, q.marks(), fb, Evaluation.of(0, 1, "", ChoiceEvaluators.defaultCategory(q)).category())
                    .withDetail(Map.of("blanks", each));
        }
    }

    public static class Numerical implements QuestionEvaluator {
        @Override public boolean supports(String t) { return "NUMERICAL".equals(t); }

        /** "1,250.50", "₹ 1250.5", "12 %" → 1250.5; null when it is not a number. */
        public static BigDecimal parse(String raw) {
            if (raw == null) {
                return null;
            }
            String s = raw.trim().replace(",", "").replaceAll("[^0-9eE+\\-.]", "");
            if (s.isEmpty() || s.equals("-") || s.equals(".")) {
                return null;
            }
            try {
                return new BigDecimal(s);
            } catch (NumberFormatException e) {
                return null;
            }
        }

        @Override
        public Evaluation evaluate(QuestionSpec q, JsonNode response) {
            JsonNode key = q.key();
            if (!key.has("value")) {
                return Evaluation.of(0, q.marks(), "This question has no answer key.", "UNKNOWN");
            }
            BigDecimal expected = new BigDecimal(key.path("value").asString("0"));
            BigDecimal given = parse(response.path("value").asString(""));
            if (given == null) {
                return Evaluation.of(0, q.marks(), "Enter a number.", "UNKNOWN");
            }
            double abs = key.path("absTol").asDouble(0.0);
            double rel = key.path("relTol").asDouble(0.0);
            double diff = given.subtract(expected).abs().doubleValue();
            double allowed = Math.max(abs, rel * expected.abs().doubleValue());
            if (diff > allowed + 1e-9) {
                String slip = looksLikeSlip(given, expected);
                return Evaluation.of(0, q.marks(), slip != null ? slip : "That is not the expected value.", slip != null ? "CARELESS" : ChoiceEvaluators.defaultCategory(q));
            }
            String unit = key.path("unit").asString("").trim();
            String givenUnit = response.path("unit").asString("").trim();
            if (!unit.isEmpty() && key.path("requireUnit").asBoolean(false) && !unit.equalsIgnoreCase(givenUnit)) {
                return Evaluation.of(0, q.marks(), "The number is right, but the unit should be " + unit + ".", "CARELESS");
            }
            return Evaluation.of(q.marks(), q.marks(), "Correct.", "NONE");
        }

        /** A value that is off by a factor of 10, 100 or 1000 is probably a decimal-point or unit slip. */
        static String looksLikeSlip(BigDecimal given, BigDecimal expected) {
            if (given.signum() == 0 || expected.signum() == 0) {
                return null;
            }
            double ratio = given.doubleValue() / expected.doubleValue();
            for (int k = 1; k <= 3; k++) {
                double f = Math.pow(10, k);
                if (Math.abs(ratio - f) < 1e-6 * f || Math.abs(ratio - 1 / f) < 1e-6 / f) {
                    return "Your digits look right but the size is off by a factor of " + (int) f + " — check the decimal point or the unit.";
                }
            }
            return null;
        }
    }

    public static class Ordering implements QuestionEvaluator {
        @Override public boolean supports(String t) { return "ORDERING".equals(t); }

        @Override
        public Evaluation evaluate(QuestionSpec q, JsonNode response) {
            List<String> expected = new ArrayList<>(ChoiceEvaluators.strings(q.key().path("order")));
            List<String> given = new ArrayList<>(ChoiceEvaluators.strings(response.path("order")));
            if (expected.isEmpty()) {
                return Evaluation.of(0, q.marks(), "This question has no answer key.", "UNKNOWN");
            }
            if (given.size() != expected.size() || !given.containsAll(expected)) {
                return Evaluation.of(0, q.marks(), "Put every item in order.", "UNKNOWN");
            }
            int inPlace = 0;
            Map<String, Object> positions = new LinkedHashMap<>();
            for (int i = 0; i < expected.size(); i++) {
                boolean ok = expected.get(i).equals(given.get(i));
                inPlace += ok ? 1 : 0;
                positions.put(given.get(i), ok);
            }
            boolean partial = q.key().path("partialCredit").asBoolean(true);
            double score = inPlace == expected.size() ? q.marks() : partial ? q.marks() * inPlace / expected.size() : 0;
            return Evaluation.of(score, q.marks(), inPlace == expected.size() ? "Correct order." : inPlace + " of " + expected.size() + " are in the right place.",
                    ChoiceEvaluators.defaultCategory(q)).withDetail(Map.of("inPlace", positions));
        }
    }
}
