package com.smartstudy.user.model;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A student's learning and appearance preferences. Every field has a sensible default, so a student
 * who skips onboarding can still learn straight away.
 *
 * @param weekdayMinutes optional per-day study minutes (overrides dailyStudyMinutes for that day)
 * @param sectionBalance share of suggestions for College Learning, 0–100 (the rest go to Skills)
 */
public record UserPreferences(
        UUID userId,
        int dailyStudyMinutes,
        Map<DayOfWeek, Integer> weekdayMinutes,
        List<DayOfWeek> restDays,
        ExplanationStyle explanationStyle,
        boolean prefersVisuals,
        String preferredLanguage,
        List<String> interests,
        boolean reducedMotion,
        ThemePreference theme,
        boolean serifLessons,
        TextScale textScale,
        int sectionBalance,
        boolean skillsPaused,
        boolean remindersEnabled,
        QuietHours quietHours) {

    /** Minutes the student has planned for a given day of the week. */
    public int minutesFor(DayOfWeek day) {
        if (weekdayMinutes != null && weekdayMinutes.containsKey(day)) {
            return weekdayMinutes.get(day);
        }
        return dailyStudyMinutes;
    }

    /** Hours during which no reminder banner is shown, e.g. 22:00–07:00. */
    public record QuietHours(String start, String end) {}
}
