package com.smartstudy.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.smartstudy.common.time.UserTimeService;
import com.smartstudy.user.model.User;
import com.smartstudy.user.repository.UserRepository;
import com.smartstudy.user.service.UserCalendar;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Days left until an exam is counted from the student's local date, not the server's UTC date. */
class UserCalendarTest {

    @Test
    void daysLeftDropsAtLocalMidnightNotUtcMidnight() {
        UUID id = UUID.randomUUID();
        User user = mock(User.class);
        when(user.timezone()).thenReturn("Asia/Kolkata");
        UserRepository users = mock(UserRepository.class);
        when(users.findById(id)).thenReturn(Optional.of(user));
        LocalDate exam = LocalDate.of(2026, 12, 15);

        // 23:59 IST on 5 Dec (18:29 UTC): 10 days left
        var before = new UserCalendar(users, new UserTimeService(Clock.fixed(Instant.parse("2026-12-05T18:29:00Z"), ZoneOffset.UTC)));
        assertThat(ChronoUnit.DAYS.between(before.today(id), exam)).isEqualTo(10);
        // 00:01 IST on 6 Dec (18:31 UTC, still 5 Dec in UTC): 9 days left
        var after = new UserCalendar(users, new UserTimeService(Clock.fixed(Instant.parse("2026-12-05T18:31:00Z"), ZoneOffset.UTC)));
        assertThat(ChronoUnit.DAYS.between(after.today(id), exam)).isEqualTo(9);
    }
}
