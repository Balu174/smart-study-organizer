package com.smartstudy.companion.service;

import com.smartstudy.companion.dto.CompanionSettingsDto;
import com.smartstudy.companion.model.CompanionSettings;
import com.smartstudy.companion.repository.CompanionSettingsRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and saves a student's companion customisation. */
@Service
public class CompanionSettingsService {

    private final CompanionSettingsRepository repository;

    public CompanionSettingsService(CompanionSettingsRepository repository) {
        this.repository = repository;
    }

    /** Returns the student's settings, creating defaults on first use. */
    @Transactional
    public CompanionSettingsDto get(UUID userId) {
        return CompanionSettingsDto.from(load(userId));
    }

    @Transactional
    public CompanionSettingsDto update(UUID userId, CompanionSettingsDto dto) {
        load(userId);
        repository.update(new CompanionSettings(userId, dto.assistantName().trim(), dto.avatarPreset(),
                dto.colorTheme(), dto.personality(),
                new CompanionSettings.CommunicationStyle(dto.communicationStyle().length(),
                        dto.communicationStyle().tone(), dto.communicationStyle().emoji()),
                dto.position(), dto.visible()));
        return get(userId);
    }

    @Transactional
    public void rename(UUID userId, String name) {
        load(userId);
        repository.updateName(userId, name.trim());
    }

    private CompanionSettings load(UUID userId) {
        return repository.findByUserId(userId).orElseGet(() -> {
            repository.insertDefaults(userId);
            return repository.findByUserId(userId).orElseThrow();
        });
    }
}
