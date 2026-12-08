package com.smartstudy.motivation;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

/**
 * Streak rules (M.18) as pure functions, so every rule is unit-tested without a database.
 * <ul>
 *   <li>A day qualifies with at least one meaningful learning action (decided elsewhere).</li>
 *   <li>A planned rest day never breaks the streak.</li>
 *   <li>One streak freeze is earned per 7 qualified days (hold at most 2) and is used automatically on a missed day.</li>
 *   <li>A broken streak can be restored by a comeback mission within 48 hours, once per 30 days.</li>
 * </ul>
 */
public final class StreakRules {

    public static final int MAX_FREEZES = 2;
    public static final int DAYS_PER_FREEZE = 7;
    public static final int COMEBACK_ACTIONS = 3;
    public static final Duration REPAIR_COOLDOWN = Duration.ofDays(30);

    private StreakRules() {}

    /** Applies the outcome of every day after {@code lastProcessed} and before {@code today} (all of them were missed). */
    public static StreakState catchUp(StreakState s, LocalDate today, Set<DayOfWeek> restDays) {
        StreakState cur = s;
        for (LocalDate d = s.lastProcessed().plusDays(1); d.isBefore(today); d = d.plusDays(1)) {
            cur = miss(cur, d, restDays);
        }
        if (cur.lastProcessed().isBefore(today.minusDays(1))) {
            cur = withProcessed(cur, today.minusDays(1));
        }
        if (cur.repairUntil() != null && today.isAfter(cur.repairUntil())) {
            cur = new StreakState(cur.current(), cur.longest(), cur.lastQualified(), cur.lastProcessed(), cur.freezes(),
                    cur.sinceFreeze(), cur.lastRepairAt(), 0, null);
        }
        return cur;
    }

    private static StreakState miss(StreakState s, LocalDate day, Set<DayOfWeek> restDays) {
        if (restDays.contains(day.getDayOfWeek()) || s.current() == 0) {
            return withProcessed(s, day);
        }
        if (s.freezes() > 0) {
            return new StreakState(s.current(), s.longest(), s.lastQualified(), day, s.freezes() - 1, s.sinceFreeze(),
                    s.lastRepairAt(), s.brokenLength(), s.repairUntil());
        }
        // Broken. The comeback window is the two days after the missed day (about 48 hours).
        return new StreakState(0, s.longest(), s.lastQualified(), day, s.freezes(), s.sinceFreeze(), s.lastRepairAt(),
                s.current(), day.plusDays(2));
    }

    /** Counts {@code today} as a qualified day. Calling it twice for the same day changes nothing. */
    public static StreakState qualify(StreakState s, LocalDate today) {
        if (!s.lastProcessed().isBefore(today)) {
            return s;
        }
        int current = s.current() + 1;
        int since = s.sinceFreeze() + 1;
        int freezes = s.freezes();
        if (since >= DAYS_PER_FREEZE && freezes < MAX_FREEZES) {
            freezes++;
            since = 0;
        }
        return new StreakState(current, Math.max(s.longest(), current), today, today, freezes, since, s.lastRepairAt(),
                s.brokenLength(), s.repairUntil());
    }

    public static boolean canRepair(StreakState s, LocalDate today, Instant now) {
        return s.brokenLength() > 0 && s.repairUntil() != null && !today.isAfter(s.repairUntil())
                && (s.lastRepairAt() == null || !s.lastRepairAt().plus(REPAIR_COOLDOWN).isAfter(now));
    }

    /** Restores the broken streak; today's own day is added on top. */
    public static StreakState repair(StreakState s, Instant now) {
        int restored = s.current() + s.brokenLength();
        return new StreakState(restored, Math.max(s.longest(), restored), s.lastQualified(), s.lastProcessed(), s.freezes(),
                s.sinceFreeze(), now, 0, null);
    }

    private static StreakState withProcessed(StreakState s, LocalDate day) {
        return new StreakState(s.current(), s.longest(), s.lastQualified(), day, s.freezes(), s.sinceFreeze(),
                s.lastRepairAt(), s.brokenLength(), s.repairUntil());
    }
}
