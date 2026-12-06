package com.smartstudy.practice.eval;

import java.util.Map;

/**
 * The result of grading one answer. {@code category} is the error category (NONE when fully correct);
 * {@code detail} carries per-item results the screen can show (which blank, which journal line…).
 */
public record Evaluation(double score, double max, boolean correct, String feedback, String category, Map<String, Object> detail) {

    public static Evaluation of(double score, double max, String feedback, String categoryWhenWrong) {
        double s = Math.max(0, Math.min(max, round(score)));
        boolean ok = s >= max - 1e-9;
        return new Evaluation(s, max, ok, feedback, ok ? "NONE" : categoryWhenWrong, Map.of());
    }

    public Evaluation withDetail(Map<String, Object> d) {
        return new Evaluation(score, max, correct, feedback, category, d);
    }

    public boolean partial() {
        return !correct && score > 0;
    }

    static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
