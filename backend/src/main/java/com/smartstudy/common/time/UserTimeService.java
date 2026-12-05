package com.smartstudy.common.time;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Service;

/**
 * Answers time questions in a student's own timezone ("what is today for this student?").
 *
 * <p>Streaks, daily missions and missed sessions depend on the student's local date: 11:30 pm in
 * Kolkata is still "today" there even though it is already the next day in UTC.
 */
@Service
public class UserTimeService {

    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Kolkata");

    private final Clock clock;

    public UserTimeService(Clock clock) {
        this.clock = clock;
    }

    public Instant now() {
        return clock.instant();
    }

    public LocalDate today(String timezone) {
        return LocalDate.ofInstant(clock.instant(), zone(timezone));
    }

    public LocalDate localDate(Instant instant, String timezone) {
        return LocalDate.ofInstant(instant, zone(timezone));
    }

    /** Parses a timezone id safely, falling back to Asia/Kolkata for unknown or empty values. */
    public static ZoneId zone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return DEFAULT_ZONE;
        }
        try {
            return ZoneId.of(timezone);
        } catch (DateTimeException e) {
            return DEFAULT_ZONE;
        }
    }

    public static boolean isValidZone(String timezone) {
        try {
            ZoneId.of(timezone);
            return true;
        } catch (DateTimeException | NullPointerException e) {
            return false;
        }
    }
}
