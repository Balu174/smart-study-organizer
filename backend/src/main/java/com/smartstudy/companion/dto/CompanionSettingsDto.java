package com.smartstudy.companion.dto;

import com.smartstudy.companion.model.CompanionSettings;
import com.smartstudy.companion.model.Personality;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response body for {@code /api/companion/settings}. */
public record CompanionSettingsDto(
        @NotBlank(message = "Give your companion a name.")
        @Size(max = 30, message = "Names can be up to 30 characters.")
        String assistantName,
        @NotNull @Pattern(regexp = "nova|orbit|leaf|spark|wave|prism|compass|owl", message = "Choose one of the avatars.")
        String avatarPreset,
        @NotNull @Pattern(regexp = "blue|indigo|teal|sage|amber|rose", message = "Choose one of the colours.")
        String colorTheme,
        @NotNull Personality personality,
        @NotNull @Valid Style communicationStyle,
        @NotNull @Pattern(regexp = "BOTTOM_RIGHT|BOTTOM_LEFT|SIDE_PANEL", message = "Choose a position.")
        String position,
        boolean visible) {

    public record Style(
            @NotNull @Pattern(regexp = "CONCISE|BALANCED|DETAILED") String length,
            @NotNull @Pattern(regexp = "CASUAL|NEUTRAL|FORMAL") String tone,
            boolean emoji) {}

    public static CompanionSettingsDto from(CompanionSettings s) {
        var st = s.communicationStyle() == null ? CompanionSettings.CommunicationStyle.defaults() : s.communicationStyle();
        return new CompanionSettingsDto(s.assistantName(), s.avatarPreset(), s.colorTheme(), s.personality(),
                new Style(st.length(), st.tone(), st.emoji()), s.position(), s.visible());
    }
}
