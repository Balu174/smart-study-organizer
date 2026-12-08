package com.smartstudy.mastery;

import java.util.Set;

/** Evidence → outcome value (M.13 table). */
public final class Outcomes {
    private Outcomes() {}

    /** Question types scored with a rubric: the outcome is the score ratio. */
    public static final Set<String> RUBRIC_TYPES = Set.of("SHORT_ANSWER", "LONG_ANSWER", "JOURNAL_ENTRY");

    public static double of(String questionType, boolean correct, int hintsUsed, boolean solutionViewed, double score, double maxScore) {
        if (RUBRIC_TYPES.contains(questionType)) {
            return maxScore <= 0 ? 0 : Math.max(0, Math.min(1, score / maxScore));
        }
        if (!correct) {
            return 0.0;
        }
        if (solutionViewed) {
            return 0.2;
        }
        if (hintsUsed >= 2) {
            return 0.45;
        }
        return hintsUsed == 1 ? 0.7 : 1.0;
    }
}
