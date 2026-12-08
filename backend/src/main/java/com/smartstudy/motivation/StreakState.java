package com.smartstudy.motivation;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A student's streak at one moment. {@code lastProcessed} is the last local day whose outcome (qualified or
 * missed) has been applied; days after it are applied lazily by {@link StreakRules#catchUp}.
 */
public record StreakState(int current, int longest, LocalDate lastQualified, LocalDate lastProcessed, int freezes,
                          int sinceFreeze, Instant lastRepairAt, int brokenLength, LocalDate repairUntil) {

    /** A new student starts with nothing to lose: the day before today counts as already processed. */
    public static StreakState fresh(LocalDate today) {
        return new StreakState(0, 0, null, today.minusDays(1), 0, 0, null, 0, null);
    }
}
