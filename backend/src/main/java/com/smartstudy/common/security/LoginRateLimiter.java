package com.smartstudy.common.security;

import com.smartstudy.common.config.AppProperties;
import com.smartstudy.common.exception.RateLimitedException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Slows down password guessing: after {@code app.login.max-failures} failed logins for the same
 * email and IP within {@code app.login.window-minutes}, further attempts are refused for a while.
 * Attempts are kept in the {@code login_attempts} table so the limit also survives restarts.
 */
@Component
public class LoginRateLimiter {

    private final NamedParameterJdbcTemplate jdbc;
    private final AppProperties props;
    private final Clock clock;

    public LoginRateLimiter(NamedParameterJdbcTemplate jdbc, AppProperties props, Clock clock) {
        this.jdbc = jdbc;
        this.props = props;
        this.clock = clock;
    }

    /** Throws {@link RateLimitedException} if this email+IP has too many recent failures. */
    public void checkAllowed(String email, String ip) {
        Instant since = clock.instant().minus(Duration.ofMinutes(props.login().windowMinutes()));
        Long failures = jdbc.queryForObject("""
                SELECT count(*) FROM login_attempts
                WHERE email = :email AND ip = :ip AND success = false AND attempted_at > :since""",
                new MapSqlParameterSource("email", email).addValue("ip", ip).addValue("since", Timestamp.from(since)),
                Long.class);
        if (failures != null && failures >= props.login().maxFailures()) {
            throw new RateLimitedException("LOGIN_RATE_LIMITED", "Too many sign-in attempts. Please wait "
                    + props.login().windowMinutes() + " minutes and try again.");
        }
    }

    /** Records an attempt in its own transaction, so a failed login is remembered even though it throws. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String email, String ip, boolean success) {
        jdbc.update("INSERT INTO login_attempts (email, ip, success, attempted_at) VALUES (:email, :ip, :success, :at)",
                new MapSqlParameterSource("email", email).addValue("ip", ip).addValue("success", success)
                        .addValue("at", Timestamp.from(clock.instant())));
    }

    /** Housekeeping: old attempts are not needed after a day. */
    @Scheduled(cron = "0 17 3 * * *")
    public void purgeOld() {
        jdbc.update("DELETE FROM login_attempts WHERE attempted_at < :cutoff",
                new MapSqlParameterSource("cutoff", Timestamp.from(clock.instant().minus(Duration.ofDays(1)))));
    }
}
