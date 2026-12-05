package com.smartstudy.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Enter your current password.") @Size(max = 128) String currentPassword,
        @NotBlank(message = "Choose a new password.") @Size(min = 8, max = 128, message = "Password must be 8–128 characters.")
        String newPassword) {}
