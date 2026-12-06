package com.smartstudy.question;

import com.smartstudy.question.QuestionDtos.Paper;
import com.smartstudy.question.QuestionDtos.PatternRow;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Counts how often units and topics appeared across the previous-year papers a student has added.
 * A "paper" is one exam year + session. Purely descriptive: it never predicts future papers.
 */
public final class PatternCounter {
    private PatternCounter() {}

    /** One previous-year question as the counter sees it. */
    public record Pyq(int year, String session, UUID unitId, List<UUID> conceptIds, BigDecimal marks) {

        Paper paper() {
            return new Paper(year, session == null ? "" : session.trim());
        }
    }

    public record Result(List<Paper> papers, List<PatternRow> units, List<PatternRow> concepts, int withoutUnit) {}

    public static Result count(List<Pyq> questions, Map<UUID, String> unitLabels, Map<UUID, String> conceptLabels) {
        Set<Paper> papers = new TreeSet<>(Comparator.comparingInt(Paper::year).reversed().thenComparing(Paper::session));
        Map<UUID, Tally> units = new LinkedHashMap<>();
        Map<UUID, Tally> concepts = new LinkedHashMap<>();
        int withoutUnit = 0;
        for (Pyq q : questions) {
            Paper p = q.paper();
            papers.add(p);
            if (q.unitId() == null) {
                withoutUnit++;
            } else {
                units.computeIfAbsent(q.unitId(), k -> new Tally()).add(p, q.marks());
            }
            for (UUID c : new HashSet<>(q.conceptIds())) {
                concepts.computeIfAbsent(c, k -> new Tally()).add(p, q.marks());
            }
        }
        int total = papers.size();
        return new Result(List.copyOf(papers), rows(units, unitLabels, total), rows(concepts, conceptLabels, total), withoutUnit);
    }

    /** "Appeared in 4 of the 5 papers you've added". */
    public static String describe(int papers, int total) {
        return "Appeared in " + papers + " of the " + total + (total == 1 ? " paper" : " papers") + " you've added";
    }

    private static List<PatternRow> rows(Map<UUID, Tally> tallies, Map<UUID, String> labels, int total) {
        List<PatternRow> out = new ArrayList<>();
        tallies.forEach((id, t) -> out.add(new PatternRow(id, labels.getOrDefault(id, "Unknown"), t.papers.size(), t.questions, t.marks,
                describe(t.papers.size(), total))));
        out.sort(Comparator.comparingInt(PatternRow::papers).reversed().thenComparing(PatternRow::questions, Comparator.reverseOrder())
                .thenComparing(PatternRow::label));
        return out;
    }

    private static final class Tally {
        final Set<Paper> papers = new HashSet<>();
        int questions;
        BigDecimal marks = BigDecimal.ZERO;

        void add(Paper p, BigDecimal m) {
            papers.add(p);
            questions++;
            if (m != null) {
                marks = marks.add(m);
            }
        }
    }
}
