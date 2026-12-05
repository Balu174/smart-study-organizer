package com.smartstudy.user.service;

import com.smartstudy.auth.dto.UserResponse;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.ValidationException;
import com.smartstudy.common.security.PasswordPolicy;
import com.smartstudy.common.time.UserTimeService;
import com.smartstudy.companion.service.CompanionSettingsService;
import com.smartstudy.user.dto.ChangePasswordRequest;
import com.smartstudy.user.dto.OnboardingRequest;
import com.smartstudy.user.dto.PreferencesDto;
import com.smartstudy.user.dto.ProfileUpdateRequest;
import com.smartstudy.user.model.User;
import com.smartstudy.user.model.UserPreferences;
import com.smartstudy.user.repository.PreferencesRepository;
import com.smartstudy.user.repository.UserRepository;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Profile, preferences, onboarding and password changes for the signed-in student. */
@Service
public class UserService {

    private final UserRepository users;
    private final PreferencesRepository preferences;
    private final CompanionSettingsService companion;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final org.springframework.context.ApplicationEventPublisher events;

    public UserService(UserRepository users, PreferencesRepository preferences, CompanionSettingsService companion,
                       PasswordEncoder encoder, PasswordPolicy policy, org.springframework.context.ApplicationEventPublisher events) {
        this.events = events;
        this.users = users;
        this.preferences = preferences;
        this.companion = companion;
        this.encoder = encoder;
        this.policy = policy;
    }

    public User require(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("Account"));
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, ProfileUpdateRequest req) {
        if (!UserTimeService.isValidZone(req.timezone())) {
            throw ValidationException.forField("timezone", "Choose a timezone from the list.");
        }
        users.updateProfile(userId, req.displayName().trim(), req.timezone());
        return UserResponse.from(require(userId));
    }

    /** Returns preferences, creating the default row if it is somehow missing. */
    @Transactional
    public UserPreferences preferences(UUID userId) {
        return preferences.findByUserId(userId).orElseGet(() -> {
            preferences.insertDefaults(userId);
            return preferences.findByUserId(userId).orElseThrow();
        });
    }

    @Transactional
    public PreferencesDto updatePreferences(UUID userId, PreferencesDto dto) {
        UserPreferences before = preferences(userId);
        if (dto.restDays().stream().distinct().count() != dto.restDays().size()) {
            throw ValidationException.forField("restDays", "Each rest day can only be chosen once.");
        }
        preferences.update(new UserPreferences(userId, dto.dailyStudyMinutes(),
                dto.weekdayMinutes() == null ? java.util.Map.of() : dto.weekdayMinutes(), dto.restDays(),
                dto.explanationStyle(), dto.prefersVisuals(), dto.preferredLanguage(),
                PreferencesRepository.cleanInterests(dto.interests()), dto.reducedMotion(), dto.theme(),
                dto.serifLessons(), dto.textScale(), dto.sectionBalance(), dto.skillsPaused(), dto.remindersEnabled(),
                dto.quietHours() == null || dto.quietHours().start() == null ? null
                        : new UserPreferences.QuietHours(dto.quietHours().start(), dto.quietHours().end())));
        UserPreferences after = preferences(userId);
        boolean timeChanged = java.util.Arrays.stream(java.time.DayOfWeek.values()).anyMatch(d -> before.minutesFor(d) != after.minutesFor(d))
                || !new java.util.HashSet<>(before.restDays()).equals(new java.util.HashSet<>(after.restDays()));
        if (timeChanged) {
            events.publishEvent(new StudyTimeChangedEvent(userId));
        }
        return PreferencesDto.from(after);
    }

    /**
     * Saves whatever the student answered during onboarding (all optional) and marks onboarding done,
     * so the dashboard can suggest one clear first step.
     */
    @Transactional
    public UserResponse completeOnboarding(UUID userId, OnboardingRequest req) {
        UserPreferences p = preferences(userId);
        preferences.update(new UserPreferences(userId,
                req.dailyStudyMinutes() != null ? req.dailyStudyMinutes() : p.dailyStudyMinutes(),
                p.weekdayMinutes(), p.restDays(),
                req.explanationStyle() != null ? req.explanationStyle() : p.explanationStyle(),
                req.prefersVisuals() != null ? req.prefersVisuals() : p.prefersVisuals(),
                p.preferredLanguage(),
                req.interests() != null ? PreferencesRepository.cleanInterests(req.interests()) : p.interests(),
                p.reducedMotion(), p.theme(), p.serifLessons(), p.textScale(), p.sectionBalance(), p.skillsPaused(),
                p.remindersEnabled(), p.quietHours()));
        if (req.assistantName() != null && !req.assistantName().isBlank()) {
            companion.rename(userId, req.assistantName());
        }
        users.completeOnboarding(userId, req.primaryIntent());
        return UserResponse.from(require(userId));
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest req) {
        User user = require(userId);
        if (!encoder.matches(req.currentPassword(), user.passwordHash())) {
            throw ValidationException.forField("currentPassword", "Your current password is not correct.");
        }
        policy.check(req.newPassword(), user.email());
        users.updatePassword(userId, encoder.encode(req.newPassword()), false);
    }
}
