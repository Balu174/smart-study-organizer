package com.smartstudy.user.controller;

import com.smartstudy.auth.dto.UserResponse;
import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.user.dto.ChangePasswordRequest;
import com.smartstudy.user.dto.OnboardingRequest;
import com.smartstudy.user.dto.PreferencesDto;
import com.smartstudy.user.dto.ProfileUpdateRequest;
import com.smartstudy.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in student's own profile and preferences. */
@RestController
@RequestMapping("/api/me")
@Tag(name = "Me", description = "Profile, preferences, onboarding, password")
public class MeController {

    private final UserService userService;
    private final CurrentUser currentUser;

    public MeController(UserService userService, CurrentUser currentUser) {
        this.userService = userService;
        this.currentUser = currentUser;
    }

    @GetMapping("/profile")
    public UserResponse profile() {
        return UserResponse.from(userService.require(currentUser.id()));
    }

    @PutMapping("/profile")
    public UserResponse updateProfile(@Valid @RequestBody ProfileUpdateRequest body) {
        return userService.updateProfile(currentUser.id(), body);
    }

    @GetMapping("/preferences")
    public PreferencesDto preferences() {
        return PreferencesDto.from(userService.preferences(currentUser.id()));
    }

    @PutMapping("/preferences")
    public PreferencesDto updatePreferences(@Valid @RequestBody PreferencesDto body) {
        return userService.updatePreferences(currentUser.id(), body);
    }

    @PostMapping("/onboarding")
    @Operation(summary = "Save onboarding answers (all optional) and finish onboarding")
    public UserResponse onboarding(@Valid @RequestBody OnboardingRequest body) {
        return userService.completeOnboarding(currentUser.id(), body);
    }

    @PostMapping("/password")
    @Operation(summary = "Change password (requires the current password)")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest body) {
        userService.changePassword(currentUser.id(), body);
        return ResponseEntity.noContent().build();
    }
}
