package com.smartstudy.companion.repository;

import com.smartstudy.common.jdbc.BaseJdbcRepository;
import com.smartstudy.common.jdbc.JsonbSupport;
import com.smartstudy.companion.model.CompanionSettings;
import com.smartstudy.companion.model.Personality;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CompanionSettingsRepository extends BaseJdbcRepository<CompanionSettings, UUID> {

    private final JsonbSupport json;

    public CompanionSettingsRepository(NamedParameterJdbcTemplate jdbc, JsonbSupport json) {
        super(jdbc, (rs, i) -> new CompanionSettings(
                uuid(rs, "user_id"),
                rs.getString("assistant_name"),
                rs.getString("avatar_preset"),
                rs.getString("color_theme"),
                Personality.valueOf(rs.getString("personality")),
                json.read(rs, "communication_style", CompanionSettings.CommunicationStyle.class),
                rs.getString("position"),
                rs.getBoolean("visible")));
        this.json = json;
    }

    public Optional<CompanionSettings> findByUserId(UUID userId) {
        return queryOne("SELECT * FROM companion_settings WHERE user_id = :userId", Map.of("userId", userId));
    }

    public void insertDefaults(UUID userId) {
        jdbc.update("INSERT INTO companion_settings (user_id) VALUES (:userId) ON CONFLICT (user_id) DO NOTHING",
                new MapSqlParameterSource("userId", userId));
    }

    public void update(CompanionSettings s) {
        jdbc.update("""
                UPDATE companion_settings SET assistant_name = :name, avatar_preset = :avatar, color_theme = :color,
                    personality = :personality, communication_style = :style, position = :position,
                    visible = :visible, updated_at = now()
                WHERE user_id = :userId""",
                new MapSqlParameterSource()
                        .addValue("userId", s.userId())
                        .addValue("name", s.assistantName())
                        .addValue("avatar", s.avatarPreset())
                        .addValue("color", s.colorTheme())
                        .addValue("personality", s.personality().name())
                        .addValue("style", json.toJsonb(s.communicationStyle()))
                        .addValue("position", s.position())
                        .addValue("visible", s.visible()));
    }

    public void updateName(UUID userId, String name) {
        jdbc.update("UPDATE companion_settings SET assistant_name = :name, updated_at = now() WHERE user_id = :userId",
                new MapSqlParameterSource("userId", userId).addValue("name", name));
    }
}
