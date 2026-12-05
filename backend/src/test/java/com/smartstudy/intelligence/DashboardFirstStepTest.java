package com.smartstudy.intelligence;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.user.model.PrimaryIntent;
import com.smartstudy.user.model.Role;
import com.smartstudy.user.model.User;
import com.smartstudy.user.model.UserStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The dashboard always offers exactly one clear first step that matches what the student came for. */
class DashboardFirstStepTest {

    private static User user(boolean onboarded, PrimaryIntent intent) {
        return new User(UUID.randomUUID(), "a@b.com", "x", "A", Role.STUDENT, "Asia/Kolkata", UserStatus.ACTIVE,
                false, onboarded, intent, null, Instant.now());
    }

    @Test
    void notOnboardedSuggestsFinishingSetup() {
        assertThat(DashboardService.firstStep(user(false, null)).action().path()).isEqualTo("/app/onboarding");
    }

    @Test
    void skillsIntentSuggestsSkillGoal() {
        assertThat(DashboardService.firstStep(user(true, PrimaryIntent.SKILLS)).title())
                .isEqualTo("Create your first skill goal");
    }

    @Test
    void collegeAndBothSuggestCollegeSetup() {
        assertThat(DashboardService.firstStep(user(true, PrimaryIntent.COLLEGE)).action().path()).isEqualTo("/app/college");
        assertThat(DashboardService.firstStep(user(true, PrimaryIntent.BOTH)).action().path()).isEqualTo("/app/college");
    }

    @Test
    void skippedIntentStillGivesAStep() {
        assertThat(DashboardService.firstStep(user(true, null))).isNotNull();
    }
}
