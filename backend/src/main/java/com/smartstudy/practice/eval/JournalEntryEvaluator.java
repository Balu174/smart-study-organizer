package com.smartstudy.practice.eval;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Journal entries: rows of account, debit and credit. Checks that the entry balances, then matches each line of the key
 * (account names are normalised: case, "A/c", "Account" and punctuation are ignored; the key may list aliases).
 */
public class JournalEntryEvaluator implements QuestionEvaluator {

    @Override public boolean supports(String t) { return "JOURNAL_ENTRY".equals(t); }

    public static String normaliseAccount(String name) {
        String s = name == null ? "" : name.toLowerCase(Locale.ROOT);
        s = s.replaceAll("\\ba/c\\b|\\baccount\\b|\\ba\\.c\\.?\\b", " ").replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
        return s;
    }

    record Line(String account, double debit, double credit) {}

    private static double amount(JsonNode n) {
        if (n == null || n.isMissingNode() || n.isNull()) {
            return 0;
        }
        BigDecimalParse p = new BigDecimalParse(n.asString(""));
        return p.value;
    }

    private record BigDecimalParse(double value) {
        BigDecimalParse(String s) {
            this(TextEvaluators.Numerical.parse(s) == null ? 0 : TextEvaluators.Numerical.parse(s).doubleValue());
        }
    }

    @Override
    public Evaluation evaluate(QuestionSpec q, JsonNode response) {
        JsonNode key = q.key().path("entries");
        if (!key.isArray() || key.isEmpty()) {
            return Evaluation.of(0, q.marks(), "This question has no answer key.", "UNKNOWN");
        }
        List<Line> given = new ArrayList<>();
        for (JsonNode r : response.path("rows")) {
            String acc = normaliseAccount(r.path("account").asString(""));
            double d = amount(r.path("debit"));
            double c = amount(r.path("credit"));
            if (!acc.isEmpty() && (d != 0 || c != 0)) {
                given.add(new Line(acc, d, c));
            }
        }
        if (given.isEmpty()) {
            return Evaluation.of(0, q.marks(), "Add the lines of the entry.", "UNKNOWN");
        }
        double totalDebit = given.stream().mapToDouble(Line::debit).sum();
        double totalCredit = given.stream().mapToDouble(Line::credit).sum();
        boolean balanced = Math.abs(totalDebit - totalCredit) < 0.005;
        boolean[] used = new boolean[given.size()];
        int matched = 0;
        List<String> missing = new ArrayList<>();
        for (JsonNode k : key) {
            List<String> names = new ArrayList<>();
            names.add(normaliseAccount(k.path("account").asString("")));
            k.path("aliases").forEach(a -> names.add(normaliseAccount(a.asString(""))));
            double d = k.path("debit").asDouble(0);
            double c = k.path("credit").asDouble(0);
            boolean found = false;
            for (int i = 0; i < given.size() && !found; i++) {
                Line g = given.get(i);
                if (!used[i] && names.contains(g.account()) && Math.abs(g.debit() - d) < 0.005 && Math.abs(g.credit() - c) < 0.005) {
                    used[i] = true;
                    matched++;
                    found = true;
                }
            }
            if (!found) {
                missing.add(k.path("account").asString("") + (d != 0 ? " Dr" : " Cr"));
            }
        }
        int extras = 0;
        for (boolean u : used) {
            extras += u ? 0 : 1;
        }
        int total = key.size();
        double fraction = Math.max(0, (matched - extras)) / (double) total;
        if (matched == total && extras == 0) {
            return Evaluation.of(q.marks(), q.marks(), balanced ? "Correct — the entry balances and every line matches." : "Every line matches.", "NONE");
        }
        String fb;
        String category;
        if (!balanced) {
            fb = "Your debits (" + fmt(totalDebit) + ") and credits (" + fmt(totalCredit) + ") are not equal. Every journal entry must balance.";
            category = "CARELESS";
        } else {
            fb = matched + " of " + total + " lines match." + (missing.isEmpty() ? "" : " Check: " + String.join(", ", missing) + ".")
                    + (extras > 0 ? " " + extras + " line(s) do not belong." : "");
            category = q.application() ? "APPLICATION" : "CONCEPTUAL";
        }
        return Evaluation.of(q.marks() * fraction, q.marks(), fb, category).withDetail(Map.of("balanced", balanced, "matchedLines", matched, "totalLines", total));
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v);
    }
}
