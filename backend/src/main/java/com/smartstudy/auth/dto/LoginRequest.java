package com.smartstudy.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/auth/login}. "rememberMe" keeps the session for 30 days instead of 8 hours. */
public record LoginRequest(
        @NotBlank(message = "Enter your email address.") @Size(max = 254) String email,
        @NotBlank(message = "Enter your password.") @Size(max = 128) String password,
        boolean rememberMe) {}
