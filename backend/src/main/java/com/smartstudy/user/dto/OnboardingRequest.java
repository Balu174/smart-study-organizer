package com.smartstudy.user.dto;

import com.smartstudy.user.model.ExplanationStyle;
import com.smartstudy.user.model.PrimaryIntent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Answers from the 3 onboarding screens. Every field is optional because every screen can be skipped.
 */
public record OnboardingRequest(
        PrimaryIntent primaryIntent,
        @Min(5) @Max(600) Integer dailyStudyMinutes,
        ExplanationStyle explanationStyle,
        Boolean prefersVisuals,
        @Size(max = 20) List<@Size(max = 40) String> interests,
        @Size(min = 1, max = 30, message = "Names can be 1–30 characters.") String assistantName) {}
