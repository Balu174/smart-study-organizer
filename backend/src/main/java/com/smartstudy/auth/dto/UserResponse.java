package com.smartstudy.auth.dto;

import com.smartstudy.user.model.PrimaryIntent;
import com.smartstudy.user.model.User;
import java.time.Instant;
import java.util.UUID;

/** What the frontend learns about the signed-in user. Never contains the password hash. */
public record UserResponse(
        UUID id,
        String email,
        String displayName,
        String role,
        String timezone,
        boolean onboardingCompleted,
        PrimaryIntent primaryIntent,
        boolean mustChangePassword,
        Instant createdAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.id(), u.email(), u.displayName(), u.role().name(), u.timezone(),
                u.onboardingCompleted(), u.primaryIntent(), u.mustChangePassword(), u.createdAt());
    }
}
