package com.smartstudy.auth.service;

import com.smartstudy.common.config.AppProperties;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.security.PasswordPolicy;
import com.smartstudy.companion.repository.CompanionSettingsRepository;
import com.smartstudy.user.model.Role;
import com.smartstudy.user.repository.PreferencesRepository;
import com.smartstudy.user.repository.UserRepository;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first admin at startup, but only if APP_ADMIN_EMAIL and APP_ADMIN_PASSWORD are set
 * and no admin exists yet. If that email already belongs to a student, the student is promoted.
 * The password is never logged.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppProperties props;
    private final UserRepository users;
    private final PreferencesRepository preferences;
    private final CompanionSettingsRepository companion;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final Clock clock;

    public AdminBootstrap(AppProperties props, UserRepository users, PreferencesRepository preferences,
                          CompanionSettingsRepository companion, PasswordEncoder encoder, PasswordPolicy policy,
                          Clock clock) {
        this.props = props;
        this.users = users;
        this.preferences = preferences;
        this.companion = companion;
        this.encoder = encoder;
        this.policy = policy;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = AuthService.normalizeEmail(props.adminEmail());
        String password = props.adminPassword();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }
        if (users.adminExists()) {
            log.info("Admin bootstrap skipped: an admin account already exists.");
            return;
        }
        var existing = users.findByEmail(email);
        if (existing.isPresent()) {
            users.updateRole(existing.get().id(), Role.ADMIN);
            log.info("Admin bootstrap: existing account promoted to ADMIN.");
            return;
        }
        try {
            policy.check(password, email);
        } catch (ValidationException e) {
            log.warn("Admin bootstrap skipped: APP_ADMIN_PASSWORD does not meet the password rules ({}).",
                    e.getMessage());
            return;
        }
        UUID id = users.insert(email, encoder.encode(password), "Admin", Role.ADMIN, "Asia/Kolkata",
                props.consentVersion(), clock.instant());
        preferences.insertDefaults(id);
        companion.insertDefaults(id);
        log.info("Admin bootstrap: admin account created from APP_ADMIN_EMAIL.");
    }
}
