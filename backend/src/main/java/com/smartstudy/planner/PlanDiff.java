package com.smartstudy.planner;

import com.smartstudy.planner.PlanModels.PlannedItem;
import com.smartstudy.planner.RoadmapRepository.ItemRow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Compares the current future sessions with a newly computed plan and explains the difference in plain words,
 * e.g. "Ledger posting — practice moved from Mon 7 Dec to Wed 9 Dec".
 */
public final class PlanDiff {
    private PlanDiff() {}

    public record Result(int moved, int resized, int added, int removed, int setAside, int restored, List<String> details) {

        public int changed() {
            return moved + resized + added + removed + setAside + restored;
        }
    }

    public static Result compare(List<ItemRow> current, List<PlannedItem> proposed) {
        Map<String, List<ItemRow>> old = new HashMap<>();
        for (ItemRow r : current) {
            old.computeIfAbsent(key(r.conceptId() == null ? null : r.conceptId().toString(), r.activityType(), r.title()),
                    k -> new ArrayList<>()).add(r);
        }
        int moved = 0, resized = 0, added = 0, setAside = 0, restored = 0;
        List<String> details = new ArrayList<>();
        for (PlannedItem p : proposed) {
            List<ItemRow> candidates = old.get(key(p.conceptId() == null ? null : p.conceptId().toString(), p.activityType(), p.title()));
            if (candidates == null || candidates.isEmpty()) {
                added++;
                if ("PENDING".equals(p.status())) {
                    details.add(p.title() + " added on " + ExamPlanner.DAY.format(p.date()));
                }
                continue;
            }
            ItemRow o = candidates.remove(0);
            boolean wasAside = "DEPRIORITISED".equals(o.status());
            boolean isAside = "DEPRIORITISED".equals(p.status());
            if (!wasAside && isAside) {
                setAside++;
                details.add(p.title() + " set aside (not enough time)");
            } else if (wasAside && !isAside) {
                restored++;
                details.add(p.title() + " is back in the plan on " + ExamPlanner.DAY.format(p.date()));
            } else if (!isAside && !Objects.equals(o.date(), p.date())) {
                moved++;
                details.add(p.title() + " moved from " + ExamPlanner.DAY.format(o.date()) + " to " + ExamPlanner.DAY.format(p.date()));
            } else if (o.minutes() != p.minutes()) {
                resized++;
                int delta = p.minutes() - o.minutes();
                details.add(p.title() + (delta < 0 ? " shortened by " + (-delta) : " lengthened by " + delta) + " minutes");
            }
        }
        int removed = old.values().stream().mapToInt(List::size).sum();
        if (removed > 0) {
            details.add(removed + (removed == 1 ? " session is" : " sessions are") + " no longer needed");
        }
        return new Result(moved, resized, added, removed, setAside, restored, details);
    }

    /** "<lead>. 3 sessions moved, 1 shortened. X moved from … to …; Y shortened by 15 minutes." */
    public static String explain(String lead, Result r) {
        List<String> counts = new ArrayList<>();
        if (r.moved() > 0) {
            counts.add(r.moved() + (r.moved() == 1 ? " session moved" : " sessions moved"));
        }
        if (r.resized() > 0) {
            counts.add(r.resized() + " changed length");
        }
        if (r.added() > 0) {
            counts.add(r.added() + " added");
        }
        if (r.setAside() > 0) {
            counts.add(r.setAside() + " set aside");
        }
        if (r.restored() > 0) {
            counts.add(r.restored() + " back in the plan");
        }
        StringBuilder sb = new StringBuilder(lead.endsWith(".") ? lead : lead + ".");
        if (!counts.isEmpty()) {
            sb.append(' ').append(capitalise(String.join(", ", counts))).append('.');
        }
        List<String> shown = r.details().subList(0, Math.min(3, r.details().size()));
        if (!shown.isEmpty()) {
            sb.append(' ').append(String.join("; ", shown));
            if (r.details().size() > shown.size()) {
                sb.append("; and ").append(r.details().size() - shown.size()).append(" more");
            }
            sb.append('.');
        }
        return sb.toString();
    }

    private static String key(String concept, String type, String title) {
        return concept + "|" + type + "|" + title;
    }

    private static String capitalise(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
