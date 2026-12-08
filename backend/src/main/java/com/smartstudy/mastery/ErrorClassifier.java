package com.smartstudy.mastery;

import java.util.Map;
import java.util.Set;

/** Error classification rules of M.13, applied in order. */
public final class ErrorClassifier {
    private ErrorClassifier() {}

    public static final Map<String, String> PLAIN = Map.of(
            "FORGOTTEN", "You knew this before, but it has faded — a short review will bring it back.",
            "CARELESS", "A slip: you usually get these right.",
            "APPLICATION", "You understand the idea but struggle to apply it.",
            "NEEDS_PRACTICE", "You are getting there — more practice will make it stick.",
            "CONCEPTUAL", "This idea is not yet understood.",
            "UNKNOWN", "Not enough information to say what went wrong.");

    static final Set<String> LOWER_LEVELS = Set.of("RECALL", "UNDERSTAND");
    static final Set<String> HIGHER_LEVELS = Set.of("APPLY", "ANALYSE");

    /**
     * @param priorState             the concept's state before this answer
     * @param daysSinceEvidence      days since the previous evidence on the concept (null if none)
     * @param recentCorrect          correct answers among the last {@code recentCount} items on the concept (before this one)
     * @param evaluatorCategory      what the answer checker / mistake analyser said (e.g. CARELESS for a slip or near miss)
     * @param correctOnLowerLevels   the student has answered RECALL/UNDERSTAND items on this concept correctly
     */
    public record Input(boolean correct, MasteryState priorState, Long daysSinceEvidence, int recentCorrect, int recentCount,
                        String evaluatorCategory, String cognitiveLevel, boolean correctOnLowerLevels, int hintsUsed) {}

    public static String classify(Input in) {
        if (in.correct()) {
            return "NONE";
        }
        if (MasteryState.STRONG.contains(in.priorState()) && in.daysSinceEvidence() != null && in.daysSinceEvidence() >= 7) {
            return "FORGOTTEN";
        }
        double accuracy = in.recentCount() == 0 ? -1 : in.recentCorrect() / (double) in.recentCount();
        if (in.recentCount() >= 5 && accuracy >= 0.8 && "CARELESS".equals(in.evaluatorCategory())) {
            return "CARELESS";
        }
        if (HIGHER_LEVELS.contains(in.cognitiveLevel()) && in.correctOnLowerLevels()) {
            return "APPLICATION";
        }
        if (accuracy >= 0.5 && accuracy <= 0.75) {
            return "NEEDS_PRACTICE";
        }
        if (LOWER_LEVELS.contains(in.cognitiveLevel())) {
            return "CONCEPTUAL";
        }
        String fallback = in.evaluatorCategory();
        return fallback == null || fallback.equals("NONE") || fallback.equals("CARELESS") ? "UNKNOWN" : fallback;
    }
}
