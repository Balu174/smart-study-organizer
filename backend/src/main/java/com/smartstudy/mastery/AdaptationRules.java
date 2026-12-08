package com.smartstudy.mastery;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** "What adapts" rules of M.13. Response time is never used here (it is at most a tie-breaker elsewhere). */
public final class AdaptationRules {
    private AdaptationRules() {}

    /** One recent answer on the concept, newest first. */
    public record Recent(boolean correct, int hintsUsed, String errorCategory) {}

    /**
     * @param decision   STEP_UP, STEP_DOWN or DIAGNOSE_PREREQUISITE
     * @param applied    false when the student's own choice overrides it
     */
    public record Decision(String decision, String reasonCode, String reasonText, boolean applied, boolean studentOverridden) {}

    static final Set<String> DIAGNOSABLE = Set.of("CONCEPTUAL", "APPLICATION");

    /** Pace level −2..+2 → factor on estimated minutes. */
    public static final Map<Integer, Double> PACE_FACTOR = Map.of(-2, 1.5, -1, 1.25, 0, 1.0, 1, 0.85, 2, 0.7);

    public static double paceFactor(int pace) {
        return PACE_FACTOR.getOrDefault(Math.max(-2, Math.min(2, pace)), 1.0);
    }

    /**
     * @param recent               the latest answers on the concept, newest first (this answer included)
     * @param weakRequiredPrereq   a REQUIRED prerequisite has score &lt; 0.6 or no evidence
     * @param paceOverride         the student's "go slower / faster" choice, or null for "let the system decide"
     */
    public static Decision decide(List<Recent> recent, boolean weakRequiredPrereq, Integer paceOverride) {
        if (recent.isEmpty()) {
            return null;
        }
        long failures = recent.stream().limit(6).filter(r -> !r.correct() && DIAGNOSABLE.contains(r.errorCategory())).count();
        if (failures >= 3 && weakRequiredPrereq) {
            return new Decision("DIAGNOSE_PREREQUISITE", "REPEATED_FAILURES_WEAK_PREREQUISITE",
                    "You missed this topic " + failures + " times and a topic it builds on looks shaky. A short check can find the gap.",
                    true, false);
        }
        List<Recent> last6 = recent.stream().limit(6).toList();
        long correct6 = last6.stream().filter(Recent::correct).count();
        boolean twoWrong = recent.size() >= 2 && !recent.get(0).correct() && !recent.get(1).correct();
        if (twoWrong || (last6.size() == 6 && correct6 <= 3)) {
            String why = twoWrong ? "Two answers in a row were incorrect, so the next explanation is simpler and the questions easier."
                    : "Accuracy was " + correct6 + " of the last 6, so the next questions are easier with more guidance.";
            boolean overridden = paceOverride != null && paceOverride > 0;
            return new Decision("STEP_DOWN", twoWrong ? "TWO_INCORRECT_IN_A_ROW" : "LOW_ACCURACY", why, !overridden, overridden);
        }
        int hints6 = last6.stream().mapToInt(Recent::hintsUsed).sum();
        if (last6.size() == 6 && correct6 / 6.0 >= 0.85 && hints6 <= 1) {
            boolean overridden = paceOverride != null && paceOverride < 0;
            return new Decision("STEP_UP", "HIGH_ACCURACY", "You answered " + correct6 + " of the last 6 correctly with at most one hint, "
                    + "so the questions get harder and explanations shorter.", !overridden, overridden);
        }
        return null;
    }
}
