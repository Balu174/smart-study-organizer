package com.smartstudy.intelligence;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Scores candidate activities and sorts them into the MUST DO / SHOULD DO / EXPLORE lanes (M.19). Pure, so the
 * lane rules are tested with fixture scenarios.
 *
 * <pre>score = urgency × importance × need × studentPreference</pre>
 * Balance rule: when an exam is 7 days away or less, at least 70% of the shown MUST/SHOULD items are academic, but
 * at least one skill item stays visible (in EXPLORE or SHOULD) unless the student paused skills.
 */
public final class NextActivityRanker {

    public static final int LANE_SIZE = 3;
    public static final double ACADEMIC_SHARE_NEAR_EXAM = 0.7;

    private NextActivityRanker() {}

    public record Candidate(String ref, String section, String lane, String title, String reason, int minutes,
                            DashboardResponse.Action action, double urgency, double importance, double need) {}

    /** What the student did to an item: PIN, SNOOZE or SKIP; {@code hiddenUntil} is the first day it may return. */
    public record ItemAction(String action, LocalDate hiddenUntil) {}

    public record Settings(int sectionBalance, boolean skillsPaused, boolean examWithinSevenDays, LocalDate today) {}

    public record Ranked(Candidate c, double score, boolean pinned) {}

    public record Result(Map<String, List<Ranked>> all, Map<String, List<Ranked>> shown, Ranked nextUp) {}

    public static double urgencyForDays(long days) {
        if (days <= 0) {
            return 1.0;
        }
        if (days == 1) {
            return 0.9;
        }
        if (days <= 3) {
            return 0.8;
        }
        if (days <= 7) {
            return 0.6;
        }
        if (days <= 14) {
            return 0.45;
        }
        return 0.3;
    }

    public static Result rank(List<Candidate> candidates, Map<String, ItemAction> actions, Settings s) {
        Map<String, List<Ranked>> all = new LinkedHashMap<>();
        for (String lane : List.of("MUST", "SHOULD", "EXPLORE")) {
            all.put(lane, new ArrayList<>());
        }
        double academicPref = 0.5 + s.sectionBalance() / 100.0;
        double skillPref = 0.5 + (100 - s.sectionBalance()) / 100.0;
        for (Candidate c : candidates) {
            boolean skill = "SKILL".equals(c.section());
            if (skill && s.skillsPaused()) {
                continue;
            }
            ItemAction a = actions.get(c.ref());
            if (a != null && !"PIN".equals(a.action()) && a.hiddenUntil() != null && s.today().isBefore(a.hiddenUntil())) {
                continue;
            }
            boolean pinned = a != null && "PIN".equals(a.action());
            double score = Math.max(0.05, c.urgency()) * Math.max(0.05, c.importance()) * Math.max(0.2, c.need()) * (skill ? skillPref : academicPref);
            all.get(c.lane()).add(new Ranked(c, pinned ? score + 1000 : score, pinned));
        }
        Comparator<Ranked> byScore = Comparator.comparingDouble(Ranked::score).reversed().thenComparing(r -> r.c().title());
        all.values().forEach(l -> l.sort(byScore));

        Map<String, List<Ranked>> shown = new LinkedHashMap<>();
        for (String lane : all.keySet()) {
            shown.put(lane, new ArrayList<>(all.get(lane).stream().limit(LANE_SIZE).toList()));
        }
        if (s.examWithinSevenDays() && !s.skillsPaused()) {
            enforceAcademicShare(all, shown);
        }
        ensureOneSkillVisible(all, shown, s);
        Ranked next = null;
        for (String lane : List.of("MUST", "SHOULD", "EXPLORE")) {
            if (!shown.get(lane).isEmpty()) {
                next = shown.get(lane).getFirst();
                break;
            }
        }
        return new Result(all, shown, next);
    }

    private static boolean skill(Ranked r) {
        return "SKILL".equals(r.c().section());
    }

    /** Keep at least 70% of the shown MUST/SHOULD items academic; displaced skill items move to EXPLORE. */
    private static void enforceAcademicShare(Map<String, List<Ranked>> all, Map<String, List<Ranked>> shown) {
        while (true) {
            int total = shown.get("MUST").size() + shown.get("SHOULD").size();
            long skills = java.util.stream.Stream.concat(shown.get("MUST").stream(), shown.get("SHOULD").stream()).filter(NextActivityRanker::skill).count();
            if (total == 0 || skills <= Math.floor((1 - ACADEMIC_SHARE_NEAR_EXAM) * total + 1e-9)) {
                return;
            }
            String lane = null;
            Ranked victim = null;
            for (String l : List.of("SHOULD", "MUST")) {
                for (Ranked r : shown.get(l)) {
                    if (skill(r) && !r.pinned() && (victim == null || r.score() < victim.score())) {
                        victim = r;
                        lane = l;
                    }
                }
            }
            if (victim == null) {
                return; // only pinned skill items remain: the student chose them
            }
            shown.get(lane).remove(victim);
            all.get(lane).remove(victim);
            all.get("EXPLORE").add(victim);
            all.get("EXPLORE").sort(Comparator.comparingDouble(Ranked::score).reversed().thenComparing(r -> r.c().title()));
            // refill the lane with the next academic item that is not shown yet
            final String fillLane = lane;
            all.get(fillLane).stream().filter(r -> !shown.get(fillLane).contains(r) && !skill(r)).findFirst().ifPresent(shown.get(fillLane)::add);
            shown.get(fillLane).sort(Comparator.comparingDouble(Ranked::score).reversed());
        }
    }

    private static void ensureOneSkillVisible(Map<String, List<Ranked>> all, Map<String, List<Ranked>> shown, Settings s) {
        if (s.skillsPaused()) {
            return;
        }
        boolean visible = java.util.stream.Stream.concat(shown.get("SHOULD").stream(), shown.get("EXPLORE").stream()).anyMatch(NextActivityRanker::skill);
        if (visible) {
            return;
        }
        // The best skill item anywhere in the lists (including ones outside the first three) is brought into EXPLORE.
        all.values().stream().flatMap(List::stream).filter(NextActivityRanker::skill).max(Comparator.comparingDouble(Ranked::score)).ifPresent(r -> {
            if (!all.get("EXPLORE").contains(r)) {
                all.get("EXPLORE").add(r);
            }
            List<Ranked> ex = shown.get("EXPLORE");
            if (ex.size() >= LANE_SIZE) {
                ex.removeLast();
            }
            ex.addFirst(r);
        });
    }
}
