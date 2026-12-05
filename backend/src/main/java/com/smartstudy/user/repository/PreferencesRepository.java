package com.smartstudy.user.repository;

import com.smartstudy.common.jdbc.BaseJdbcRepository;
import com.smartstudy.common.jdbc.JsonbSupport;
import com.smartstudy.user.model.ExplanationStyle;
import com.smartstudy.user.model.TextScale;
import com.smartstudy.user.model.ThemePreference;
import com.smartstudy.user.model.UserPreferences;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;

/** JDBC access to {@code user_preferences} (one row per user). Shows jsonb and text[] column mapping. */
@Repository
public class PreferencesRepository extends BaseJdbcRepository<UserPreferences, UUID> {

    private static final TypeReference<Map<DayOfWeek, Integer>> WEEKDAY_MAP = new TypeReference<>() {};

    private final JsonbSupport json;

    public PreferencesRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        super(jdbc, (rs, i) -> map(rs, json));
        this.json = json;
    }

    private static UserPreferences map(ResultSet rs, JsonbSupport json) throws SQLException {
        Map<DayOfWeek, Integer> weekday = json.read(rs, "weekday_minutes", WEEKDAY_MAP);
        return new UserPreferences(
                uuid(rs, "user_id"),
                rs.getInt("daily_study_minutes"),
                weekday == null ? Map.of() : new EnumMap<>(weekday),
                textArray(rs, "rest_days").stream().map(DayOfWeek::valueOf).toList(),
                ExplanationStyle.valueOf(rs.getString("preferred_explanation_style")),
                rs.getBoolean("prefers_visuals"),
                rs.getString("preferred_language"),
                textArray(rs, "interests"),
                rs.getBoolean("reduced_motion"),
                ThemePreference.valueOf(rs.getString("theme")),
                rs.getBoolean("serif_lessons"),
                TextScale.valueOf(rs.getString("text_scale")),
                rs.getInt("section_balance"),
                rs.getBoolean("skills_paused"),
                rs.getBoolean("reminders_enabled"),
                json.read(rs, "quiet_hours", UserPreferences.QuietHours.class));
    }

    public Optional<UserPreferences> findByUserId(UUID userId) {
        return queryOne("SELECT * FROM user_preferences WHERE user_id = :userId", Map.of("userId", userId));
    }

    /** Creates the default preferences row for a new user. */
    public void insertDefaults(UUID userId) {
        jdbc.update("INSERT INTO user_preferences (user_id) VALUES (:userId) ON CONFLICT (user_id) DO NOTHING",
                new MapSqlParameterSource("userId", userId));
    }

    public void update(UserPreferences p) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userId", p.userId())
                .addValue("daily", p.dailyStudyMinutes())
                .addValue("weekday", json.toJsonb(p.weekdayMinutes() == null || p.weekdayMinutes().isEmpty()
                        ? null : p.weekdayMinutes()))
                .addValue("restDays", p.restDays().stream().map(DayOfWeek::name).toArray(String[]::new))
                .addValue("style", p.explanationStyle().name())
                .addValue("visuals", p.prefersVisuals())
                .addValue("lang", p.preferredLanguage())
                .addValue("interests", p.interests().toArray(String[]::new))
                .addValue("reducedMotion", p.reducedMotion())
                .addValue("theme", p.theme().name())
                .addValue("serif", p.serifLessons())
                .addValue("textScale", p.textScale().name())
                .addValue("balance", p.sectionBalance())
                .addValue("skillsPaused", p.skillsPaused())
                .addValue("reminders", p.remindersEnabled())
                .addValue("quiet", json.toJsonb(p.quietHours()));
        jdbc.update("""
                UPDATE user_preferences SET
                    daily_study_minutes = :daily, weekday_minutes = :weekday, rest_days = :restDays,
                    preferred_explanation_style = :style, prefers_visuals = :visuals, preferred_language = :lang,
                    interests = :interests, reduced_motion = :reducedMotion, theme = :theme, serif_lessons = :serif,
                    text_scale = :textScale, section_balance = :balance, skills_paused = :skillsPaused,
                    reminders_enabled = :reminders, quiet_hours = :quiet, updated_at = now()
                WHERE user_id = :userId""", params);
    }

    /** Convenience for tests and services needing an immutable copy with a changed list. */
    public static List<String> cleanInterests(List<String> raw) {
        return raw == null ? List.of() : raw.stream().map(String::trim).filter(s -> !s.isEmpty())
                .distinct().limit(20).toList();
    }
}
