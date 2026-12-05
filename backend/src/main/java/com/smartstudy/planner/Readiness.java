package com.smartstudy.planner;

import java.util.List;

/**
 * Exam readiness — deliberately separate from mastery (they are shown side by side, never merged).
 * topicReadiness = 0.5 × mastery + 0.5 × examStylePerformance. Without any exam-style attempts the second term
 * gets a coverage penalty of 0.5: it uses half of the mastery score (decision E-33).
 */
public final class Readiness {
    private Readiness() {}

    public static final String NOTE = "This is a guide based on your practice, not a prediction of your marks.";

    public static double topic(double mastery, Double examStylePerformance) {
        double second = examStylePerformance != null ? examStylePerformance : 0.5 * mastery;
        return clamp(0.5 * mastery + 0.5 * second);
    }

    public record Weighted(double weight, double value) {}

    /** Σ(weight × value) / Σ weight, or 0 when there is nothing to weigh. */
    public static double weightedAverage(List<Weighted> values) {
        double w = values.stream().mapToDouble(Weighted::weight).sum();
        return w == 0 ? 0 : clamp(values.stream().mapToDouble(v -> v.weight() * v.value()).sum() / w);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
