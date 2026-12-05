package com.smartstudy.user.dto;

import com.smartstudy.user.model.ExplanationStyle;
import com.smartstudy.user.model.TextScale;
import com.smartstudy.user.model.ThemePreference;
import com.smartstudy.user.model.UserPreferences;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;

/** Request/response body for {@code /api/me/preferences}. */
public record PreferencesDto(
        @Min(value = 5, message = "At least 5 minutes a day.") @Max(value = 600, message = "At most 600 minutes a day.")
        int dailyStudyMinutes,
        Map<DayOfWeek, @Min(0) @Max(600) Integer> weekdayMinutes,
        @NotNull @Size(max = 2, message = "You can choose up to 2 rest days a week.") List<DayOfWeek> restDays,
        @NotNull ExplanationStyle explanationStyle,
        boolean prefersVisuals,
        @NotNull @Pattern(regexp = "[a-z]{2}", message = "Use a two-letter language code.") String preferredLanguage,
        @NotNull @Size(max = 20, message = "Choose up to 20 interests.") List<@Size(max = 40) String> interests,
        boolean reducedMotion,
        @NotNull ThemePreference theme,
        boolean serifLessons,
        @NotNull TextScale textScale,
        @Min(0) @Max(100) int sectionBalance,
        boolean skillsPaused,
        boolean remindersEnabled,
        @Valid QuietHours quietHours) {

    public record QuietHours(
            @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d", message = "Use HH:MM.") String start,
            @Pattern(regexp = "([01]\\d|2[0-3]):[0-5]\\d", message = "Use HH:MM.") String end) {}

    public static PreferencesDto from(UserPreferences p) {
        return new PreferencesDto(p.dailyStudyMinutes(), p.weekdayMinutes(), p.restDays(), p.explanationStyle(),
                p.prefersVisuals(), p.preferredLanguage(), p.interests(), p.reducedMotion(), p.theme(),
                p.serifLessons(), p.textScale(), p.sectionBalance(), p.skillsPaused(), p.remindersEnabled(),
                p.quietHours() == null ? null : new QuietHours(p.quietHours().start(), p.quietHours().end()));
    }
}
