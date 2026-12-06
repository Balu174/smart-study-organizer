package com.smartstudy.auth.service;

import com.smartstudy.auth.dto.LoginRequest;
import com.smartstudy.auth.dto.RegisterRequest;
import com.smartstudy.auth.dto.UserResponse;
import com.smartstudy.common.config.AppProperties;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.UnauthorizedException;
import com.smartstudy.common.security.LoginRateLimiter;
import com.smartstudy.common.security.PasswordPolicy;
import com.smartstudy.common.time.UserTimeService;
import com.smartstudy.companion.repository.CompanionSettingsRepository;
import com.smartstudy.user.model.Role;
import com.smartstudy.user.model.User;
import com.smartstudy.user.repository.PreferencesRepository;
import com.smartstudy.user.repository.UserRepository;
import java.time.Clock;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registration and password checking. Creating the HTTP session is done by
 * {@link SessionLoginHelper} because it needs the servlet request/response.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final PreferencesRepository preferences;
    private final CompanionSettingsRepository companionSettings;
    private final PasswordEncoder encoder;
    private final PasswordPolicy passwordPolicy;
    private final AuthenticationManager authenticationManager;
    private final LoginRateLimiter rateLimiter;
    private final AppProperties props;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public AuthService(UserRepository users, PreferencesRepository preferences,
                       CompanionSettingsRepository companionSettings, PasswordEncoder encoder,
                       PasswordPolicy passwordPolicy, AuthenticationManager authenticationManager,
                       LoginRateLimiter rateLimiter, AppProperties props, Clock clock, ApplicationEventPublisher events) {
        this.users = users;
        this.preferences = preferences;
        this.companionSettings = companionSettings;
        this.encoder = encoder;
        this.passwordPolicy = passwordPolicy;
        this.authenticationManager = authenticationManager;
        this.rateLimiter = rateLimiter;
        this.props = props;
        this.clock = clock;
        this.events = events;
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Creates a student account with default preferences and companion settings (one transaction).
     *
     * @return the new user
     * @throws ConflictException with code EMAIL_TAKEN if the email is already registered
     */
    @Transactional
    public User register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        passwordPolicy.check(request.password(), email);
        if (users.existsByEmail(email)) {
            throw emailTaken();
        }
        String timezone = request.timezone() != null && UserTimeService.isValidZone(request.timezone())
                ? request.timezone() : UserTimeService.DEFAULT_ZONE.getId();
        UUID id;
        try {
            id = users.insert(email, encoder.encode(request.password()), request.displayName().trim(), Role.STUDENT,
                    timezone, props.consentVersion(), clock.instant());
        } catch (DuplicateKeyException e) {
            throw emailTaken();      // two registrations raced; the unique index caught it
        }
        preferences.insertDefaults(id);
        companionSettings.insertDefaults(id);
        log.info("New student account created");
        return users.findById(id).orElseThrow();
    }

    /**
     * Checks email + password, applying the login rate limit.
     *
     * @return the authenticated Spring Security {@link Authentication}
     */
    public Authentication authenticate(LoginRequest request, String ip) {
        String email = normalizeEmail(request.email());
        rateLimiter.checkAllowed(email, ip);
        try {
            Authentication auth = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
            rateLimiter.record(email, ip, true);
            return auth;
        } catch (AuthenticationException e) {
            rateLimiter.record(email, ip, false);
            throw new UnauthorizedException("LOGIN_FAILED", "That email and password don't match. Please try again.");
        }
    }

    public void recordLogin(UUID userId) {
        boolean first = users.findById(userId).map(u -> u.lastLoginAt() == null).orElse(false);
        users.updateLastLogin(userId, clock.instant());
        events.publishEvent(new UserLoggedInEvent(userId, first));
    }

    public UserResponse me(UUID userId) {
        return users.findById(userId).map(UserResponse::from).orElseThrow(() -> new NotFoundException("Account"));
    }

    private static ConflictException emailTaken() {
        return new ConflictException("EMAIL_TAKEN",
                "An account with this email already exists. Try signing in instead.");
    }
}
