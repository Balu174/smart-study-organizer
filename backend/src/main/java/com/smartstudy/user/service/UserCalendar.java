package com.smartstudy.user.service;

import com.smartstudy.common.time.UserTimeService;
import com.smartstudy.user.repository.UserRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** "Today" and the timezone for a specific student (days-left counts, plans and streaks depend on it). */
@Component
public class UserCalendar {

    private final UserRepository users;
    private final UserTimeService time;

    public UserCalendar(UserRepository users, UserTimeService time) {
        this.users = users;
        this.time = time;
    }

    public String timezone(UUID userId) {
        return users.findById(userId).map(u -> u.timezone()).orElse(UserTimeService.DEFAULT_ZONE.getId());
    }

    public ZoneId zone(UUID userId) {
        return UserTimeService.zone(timezone(userId));
    }

    public LocalDate today(UUID userId) {
        return time.today(timezone(userId));
    }
}
