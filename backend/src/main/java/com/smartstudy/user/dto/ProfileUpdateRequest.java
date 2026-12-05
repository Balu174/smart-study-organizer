package com.smartstudy.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @NotBlank(message = "Tell us what to call you.") @Size(max = 60, message = "Name can be up to 60 characters.")
        String displayName,
        @NotBlank(message = "Choose a timezone.") @Size(max = 64) String timezone) {}
