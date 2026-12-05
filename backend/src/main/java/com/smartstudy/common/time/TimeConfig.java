package com.smartstudy.common.time;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the application {@link Clock}. Services ask this bean for "now" instead of calling
 * {@code Instant.now()} directly, so tests can replace it with a fixed clock and check
 * time-dependent rules (streaks, plans, reviews) exactly.
 */
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
