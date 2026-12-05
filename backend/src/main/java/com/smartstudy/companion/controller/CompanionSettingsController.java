package com.smartstudy.companion.controller;

import com.smartstudy.common.security.CurrentUser;
import com.smartstudy.companion.dto.CompanionSettingsDto;
import com.smartstudy.companion.service.CompanionSettingsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/companion/settings")
@Tag(name = "Companion", description = "Companion customisation")
public class CompanionSettingsController {

    private final CompanionSettingsService service;
    private final CurrentUser currentUser;

    public CompanionSettingsController(CompanionSettingsService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public CompanionSettingsDto get() {
        return service.get(currentUser.id());
    }

    @PutMapping
    public CompanionSettingsDto update(@Valid @RequestBody CompanionSettingsDto body) {
        return service.update(currentUser.id(), body);
    }
}
