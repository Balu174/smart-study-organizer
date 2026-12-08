package com.smartstudy.mastery;

import java.util.List;

/** Spaced review intervals: 1, 3, 7, 14, 30, 60 days. A pass advances, a failure (or FORGOTTEN) resets to 1 day. */
public final class SpacedReview {
    private SpacedReview() {}

    public static final List<Integer> INTERVALS = List.of(1, 3, 7, 14, 30, 60);

    public static int advance(Integer current) {
        if (current == null) {
            return INTERVALS.getFirst();
        }
        for (int i : INTERVALS) {
            if (i > current) {
                return i;
            }
        }
        return INTERVALS.getLast();
    }

    public static int reset() {
        return INTERVALS.getFirst();
    }
}
