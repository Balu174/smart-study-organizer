package com.smartstudy.user.model;

import java.time.Instant;
import java.util.UUID;

/**
 * A registered person. Immutable record: changes go through {@code UserRepository} update methods.
 * The password hash never leaves the backend (DTOs do not include it).
 */
public record User(
        UUID id,
        String email,
        String passwordHash,
        String displayName,
        Role role,
        String timezone,
        UserStatus status,
        boolean mustChangePassword,
        boolean onboardingCompleted,
        PrimaryIntent primaryIntent,
        Instant lastLoginAt,
        Instant createdAt) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
