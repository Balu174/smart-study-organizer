package com.smartstudy.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartstudy.companion.repository.CompanionSettingsRepository;
import com.smartstudy.support.IntegrationTestBase;
import com.smartstudy.user.model.PrimaryIntent;
import com.smartstudy.user.model.Role;
import com.smartstudy.user.model.TextScale;
import com.smartstudy.user.model.UserPreferences;
import com.smartstudy.user.repository.PreferencesRepository;
import com.smartstudy.user.repository.UserRepository;
import java.time.DayOfWeek;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

/** Repository tests against real PostgreSQL (Flyway-migrated schema). */
class UserRepositoryIntegrationTest extends IntegrationTestBase {

    @Autowired
    UserRepository users;

    @Autowired
    PreferencesRepository preferences;

    @Autowired
    CompanionSettingsRepository companion;

    private UUID newUser() {
        return users.insert("repo-" + UUID.randomUUID() + "@example.com", "{bcrypt}hash", "Repo", Role.STUDENT,
                "Asia/Kolkata", "v1", Instant.now());
    }

    @Test
    void insertFindAndUpdateUser() {
        UUID id = newUser();
        assertThat(users.findById(id)).hasValueSatisfying(u -> {
            assertThat(u.role()).isEqualTo(Role.STUDENT);
            assertThat(u.onboardingCompleted()).isFalse();
        });
        users.completeOnboarding(id, PrimaryIntent.SKILLS);
        users.updateProfile(id, "New Name", "Europe/London");
        var u = users.findById(id).orElseThrow();
        assertThat(u.primaryIntent()).isEqualTo(PrimaryIntent.SKILLS);
        assertThat(u.displayName()).isEqualTo("New Name");
        assertThat(u.timezone()).isEqualTo("Europe/London");
        assertThat(users.findByEmail(u.email())).isPresent();
    }

    @Test
    void duplicateEmailIsRejectedByUniqueIndex() {
        String email = "dup-" + UUID.randomUUID() + "@example.com";
        users.insert(email, "h", "A", Role.STUDENT, "Asia/Kolkata", "v1", Instant.now());
        assertThatThrownBy(() -> users.insert(email, "h", "B", Role.STUDENT, "Asia/Kolkata", "v1", Instant.now()))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void upperCaseEmailIsRejectedByCheckConstraint() {
        assertThatThrownBy(() -> users.insert("Upper-" + UUID.randomUUID() + "@X.com", "h", "A", Role.STUDENT,
                "Asia/Kolkata", "v1", Instant.now())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void preferencesJsonbAndArrayRoundTrip() {
        UUID id = newUser();
        preferences.insertDefaults(id);
        UserPreferences defaults = preferences.findByUserId(id).orElseThrow();
        assertThat(defaults.dailyStudyMinutes()).isEqualTo(30);
        assertThat(defaults.restDays()).isEmpty();

        preferences.update(new UserPreferences(id, 45, Map.of(DayOfWeek.MONDAY, 90), List.of(DayOfWeek.SUNDAY),
                defaults.explanationStyle(), false, "en", List.of("AI", "Finance"), true, defaults.theme(), true,
                TextScale.LG, 80, true, false, new UserPreferences.QuietHours("22:00", "07:00")));
        UserPreferences p = preferences.findByUserId(id).orElseThrow();
        assertThat(p.minutesFor(DayOfWeek.MONDAY)).isEqualTo(90);
        assertThat(p.minutesFor(DayOfWeek.TUESDAY)).isEqualTo(45);
        assertThat(p.restDays()).containsExactly(DayOfWeek.SUNDAY);
        assertThat(p.interests()).containsExactly("AI", "Finance");
        assertThat(p.quietHours()).isEqualTo(new UserPreferences.QuietHours("22:00", "07:00"));
        assertThat(p.textScale()).isEqualTo(TextScale.LG);
    }

    @Test
    void companionDefaultsAreNova() {
        UUID id = newUser();
        companion.insertDefaults(id);
        assertThat(companion.findByUserId(id)).hasValueSatisfying(c -> {
            assertThat(c.assistantName()).isEqualTo("Nova");
            assertThat(c.communicationStyle().length()).isEqualTo("BALANCED");
        });
    }

    @Test
    void deletingAUserCascadesToOwnedRows() {
        UUID id = newUser();
        preferences.insertDefaults(id);
        companion.insertDefaults(id);
        users.deleteById(id);
        assertThat(preferences.findByUserId(id)).isEmpty();
        assertThat(companion.findByUserId(id)).isEmpty();
    }
}
