package com.smartstudy.motivation;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.common.time.UserTimeService;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StreakRulesTest {

    static final LocalDate MON = LocalDate.of(2026, 12, 7);
    static final Set<DayOfWeek> NO_REST = EnumSet.noneOf(DayOfWeek.class);

    /** A student who learned on each of the given consecutive days ending the day before {@code today}. */
    static StreakState learnedDays(int days, LocalDate today) {
        StreakState s = StreakState.fresh(today.minusDays(days));
        for (int i = days; i >= 1; i--) {
            LocalDate d = today.minusDays(i);
            s = StreakRules.qualify(StreakRules.catchUp(s, d, NO_REST), d);
        }
        return s;
    }

    @Test
    void consecutiveQualifiedDaysGrowTheStreakAndSameDayTwiceCountsOnce() {
        StreakState s = StreakState.fresh(MON);
        s = StreakRules.qualify(StreakRules.catchUp(s, MON, NO_REST), MON);
        s = StreakRules.qualify(s, MON);
        assertThat(s.current()).isEqualTo(1);
        s = StreakRules.qualify(StreakRules.catchUp(s, MON.plusDays(1), NO_REST), MON.plusDays(1));
        assertThat(s.current()).isEqualTo(2);
        assertThat(s.longest()).isEqualTo(2);
    }

    @Test
    void aMissedDayBreaksTheStreakWhenThereIsNoFreezeOrRestDay() {
        StreakState s = learnedDays(3, MON);              // learned Fri, Sat, Sun
        s = StreakRules.catchUp(s, MON.plusDays(2), NO_REST); // Mon missed, now Wednesday
        assertThat(s.current()).isZero();
        assertThat(s.brokenLength()).isEqualTo(3);
        assertThat(s.longest()).isEqualTo(3);
    }

    @Test
    void plannedRestDaysNeverBreakTheStreak() {
        StreakState s = learnedDays(3, MON);                   // up to Sunday
        s = StreakRules.catchUp(s, MON.plusDays(2), EnumSet.of(DayOfWeek.MONDAY)); // Monday is a rest day
        // Tuesday was not a rest day and was missed
        assertThat(s.current()).isZero();
        StreakState rest = StreakRules.catchUp(learnedDays(3, MON), MON.plusDays(1), EnumSet.of(DayOfWeek.MONDAY));
        assertThat(rest.current()).isEqualTo(3);
        assertThat(rest.brokenLength()).isZero();
    }

    @Test
    void oneFreezeIsEarnedPerSevenQualifiedDaysHoldsAtMostTwoAndIsUsedAutomatically() {
        StreakState s = learnedDays(7, MON);
        assertThat(s.freezes()).isEqualTo(1);
        s = learnedDays(21, MON);
        assertThat(s.freezes()).isEqualTo(2);
        s = learnedDays(28, MON);
        assertThat(s.freezes()).isEqualTo(2);                      // capped
        StreakState used = StreakRules.catchUp(learnedDays(7, MON), MON.plusDays(1), NO_REST); // Monday missed, freeze used
        assertThat(used.current()).isEqualTo(7);
        assertThat(used.freezes()).isZero();
        assertThat(used.brokenLength()).isZero();
    }

    @Test
    void aBrokenStreakCanBeRestoredWithinTwoDaysOnceEveryThirtyDays() {
        StreakState broken = StreakRules.catchUp(learnedDays(4, MON), MON.plusDays(1), NO_REST); // Monday missed -> broken on Tuesday
        // learnedDays(4, MON) = Thu..Sun; Monday missed; today is Tuesday
        assertThat(broken.brokenLength()).isEqualTo(4);
        Instant now = Instant.parse("2026-12-08T10:00:00Z");
        assertThat(StreakRules.canRepair(broken, MON.plusDays(1), now)).isTrue();
        StreakState back = StreakRules.repair(StreakRules.qualify(broken, MON.plusDays(1)), now);
        assertThat(back.current()).isEqualTo(5);                   // 4 restored + today
        assertThat(back.brokenLength()).isZero();

        // too late: the window is the two days after the missed day
        assertThat(StreakRules.canRepair(broken, MON.plusDays(3), now)).isFalse();
        assertThat(StreakRules.catchUp(broken, MON.plusDays(3), NO_REST).brokenLength()).isZero();

        // second repair inside 30 days is refused
        StreakState again = new StreakState(0, 5, null, MON, 0, 0, now, 3, MON.plusDays(2));
        assertThat(StreakRules.canRepair(again, MON.plusDays(1), now.plusSeconds(86400L * 10))).isFalse();
        assertThat(StreakRules.canRepair(again, MON.plusDays(1), now.plusSeconds(86400L * 31))).isTrue();
    }

    @Test
    void aNewStudentCannotBreakAStreakTheyNeverHad() {
        StreakState s = StreakRules.catchUp(StreakState.fresh(MON), MON.plusDays(10), NO_REST);
        assertThat(s.current()).isZero();
        assertThat(s.brokenLength()).isZero();
    }

    @Test
    void elevenThirtyPmInKolkataIsStillThatLocalDay() {
        UserTimeService time = new UserTimeService(java.time.Clock.fixed(Instant.parse("2026-12-07T18:00:00Z"), java.time.ZoneOffset.UTC));
        // 18:00 UTC = 23:30 IST on 7 December; in UTC it is also the 7th, but at 20:00 UTC it is already the 8th for UTC, still the 8th 01:30 IST
        assertThat(time.today("Asia/Kolkata")).isEqualTo(LocalDate.of(2026, 12, 7));
        UserTimeService later = new UserTimeService(java.time.Clock.fixed(Instant.parse("2026-12-07T19:00:00Z"), java.time.ZoneOffset.UTC));
        assertThat(later.today("Asia/Kolkata")).isEqualTo(LocalDate.of(2026, 12, 8));   // 00:30 IST: a new day
        assertThat(time.localDate(Instant.parse("2026-12-07T18:00:00Z"), "America/Los_Angeles")).isEqualTo(LocalDate.of(2026, 12, 7));
    }

    @Test
    void xpForPracticeScalesFromFiveToTenWithDifficulty() {
        assertThat(XpService.practiceAmount(1)).isEqualTo(5);
        assertThat(XpService.practiceAmount(3)).isEqualTo(8);
        assertThat(XpService.practiceAmount(5)).isEqualTo(10);
        assertThat(XpService.practiceAmount(null)).isEqualTo(8);
    }
}
