package com.smartstudy.auth.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/auth/register}. Field messages are shown directly to the student. */
public record RegisterRequest(
        @NotBlank(message = "Enter your email address.")
        @Email(message = "That doesn't look like an email address.")
        @Size(max = 254, message = "Email is too long.")
        String email,
        @NotBlank(message = "Choose a password.")
        @Size(min = 8, max = 128, message = "Password must be 8–128 characters.")
        String password,
        @NotBlank(message = "Tell us what to call you.")
        @Size(max = 60, message = "Name can be up to 60 characters.")
        String displayName,
        @Size(max = 64) String timezone,
        @AssertTrue(message = "You must be 18 or older to use this app.")
        boolean ageConfirmed18Plus,
        @AssertTrue(message = "Please read and accept the privacy notice.")
        boolean acceptPrivacyNotice) {}
