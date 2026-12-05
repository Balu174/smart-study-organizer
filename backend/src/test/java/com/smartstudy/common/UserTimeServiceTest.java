package com.smartstudy.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.common.time.UserTimeService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** "Today" depends on the student's timezone, which matters for streaks and plans. */
class UserTimeServiceTest {

    @Test
    void elevenThirtyPmInKolkataIsStillTheSameLocalDayThoughUtcIsEarlier() {
        // 2026-12-05 18:00 UTC = 23:30 IST on 5 December
        Clock clock = Clock.fixed(Instant.parse("2026-12-05T18:00:00Z"), ZoneOffset.UTC);
        UserTimeService time = new UserTimeService(clock);
        assertThat(time.today("Asia/Kolkata")).isEqualTo(LocalDate.of(2026, 12, 5));
    }

    @Test
    void justAfterMidnightInKolkataIsTheNextDay() {
        // 2026-12-05 18:31 UTC = 00:01 IST on 6 December, while UTC is still 5 December
        Clock clock = Clock.fixed(Instant.parse("2026-12-05T18:31:00Z"), ZoneOffset.UTC);
        UserTimeService time = new UserTimeService(clock);
        assertThat(time.today("Asia/Kolkata")).isEqualTo(LocalDate.of(2026, 12, 6));
        assertThat(time.today("UTC")).isEqualTo(LocalDate.of(2026, 12, 5));
    }

    @Test
    void unknownTimezoneFallsBackToKolkata() {
        assertThat(UserTimeService.zone("Not/AZone")).isEqualTo(UserTimeService.DEFAULT_ZONE);
        assertThat(UserTimeService.zone(null)).isEqualTo(UserTimeService.DEFAULT_ZONE);
        assertThat(UserTimeService.isValidZone("Europe/London")).isTrue();
        assertThat(UserTimeService.isValidZone("Mars/Base")).isFalse();
    }
}
