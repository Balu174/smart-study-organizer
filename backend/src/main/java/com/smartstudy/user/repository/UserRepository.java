package com.smartstudy.user.repository;

import com.smartstudy.common.jdbc.BaseJdbcRepository;
import com.smartstudy.user.model.PrimaryIntent;
import com.smartstudy.user.model.Role;
import com.smartstudy.user.model.User;
import com.smartstudy.user.model.UserStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * JDBC access to the {@code users} table. Every statement uses named parameters (":email"), which
 * Spring binds through a PreparedStatement.
 */
@Repository
public class UserRepository extends BaseJdbcRepository<User, UUID> {

    private static final String COLUMNS = """
            id, email, password_hash, display_name, role, timezone, status, must_change_password,
            onboarding_completed, primary_intent, last_login_at, created_at""";

    public UserRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc, UserRepository::mapRow);
    }

    private static User mapRow(ResultSet rs, int rowNum) throws SQLException {
        String intent = rs.getString("primary_intent");
        return new User(
                uuid(rs, "id"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("display_name"),
                Role.valueOf(rs.getString("role")),
                rs.getString("timezone"),
                UserStatus.valueOf(rs.getString("status")),
                rs.getBoolean("must_change_password"),
                rs.getBoolean("onboarding_completed"),
                intent == null ? null : PrimaryIntent.valueOf(intent),
                instant(rs, "last_login_at"),
                instant(rs, "created_at"));
    }

    /** Looks up the signed-in user's own row. (Users only ever read themselves through this.) */
    public Optional<User> findById(UUID id) {
        return queryOne("SELECT " + COLUMNS + " FROM users WHERE id = :id", Map.of("id", id));
    }

    public Optional<User> findByEmail(String normalizedEmail) {
        return queryOne("SELECT " + COLUMNS + " FROM users WHERE email = :email", Map.of("email", normalizedEmail));
    }

    public boolean existsByEmail(String normalizedEmail) {
        return count("SELECT count(*) FROM users WHERE email = :email",
                new MapSqlParameterSource("email", normalizedEmail)) > 0;
    }

    public boolean adminExists() {
        return count("SELECT count(*) FROM users WHERE role = 'ADMIN'", new MapSqlParameterSource()) > 0;
    }

    public long countByRole(Role role) {
        return count("SELECT count(*) FROM users WHERE role = :role", new MapSqlParameterSource("role", role.name()));
    }

    /** Inserts a new user and returns the generated id. */
    public UUID insert(String email, String passwordHash, String displayName, Role role, String timezone,
                       String consentVersion, Instant consentAt) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("email", email)
                .addValue("hash", passwordHash)
                .addValue("name", displayName)
                .addValue("role", role.name())
                .addValue("tz", timezone)
                .addValue("consentVersion", consentVersion)
                .addValue("consentAt", ts(consentAt));
        return jdbc.queryForObject("""
                INSERT INTO users (email, password_hash, display_name, role, timezone, age_confirmed_18_plus,
                                   consent_version, consent_at)
                VALUES (:email, :hash, :name, :role, :tz, true, :consentVersion, :consentAt)
                RETURNING id""", p, UUID.class);
    }

    public void updateLastLogin(UUID id, Instant when) {
        jdbc.update("UPDATE users SET last_login_at = :when WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("when", ts(when)));
    }

    public void updateProfile(UUID id, String displayName, String timezone) {
        jdbc.update("UPDATE users SET display_name = :name, timezone = :tz, updated_at = now() WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("name", displayName).addValue("tz", timezone));
    }

    public void updatePassword(UUID id, String passwordHash, boolean mustChange) {
        jdbc.update("""
                UPDATE users SET password_hash = :hash, must_change_password = :mustChange, updated_at = now()
                WHERE id = :id""",
                new MapSqlParameterSource("id", id).addValue("hash", passwordHash).addValue("mustChange", mustChange));
    }

    public void completeOnboarding(UUID id, PrimaryIntent intent) {
        jdbc.update("""
                UPDATE users SET onboarding_completed = true, primary_intent = :intent, updated_at = now()
                WHERE id = :id""",
                new MapSqlParameterSource("id", id).addValue("intent", intent == null ? null : intent.name()));
    }

    public void updateRole(UUID id, Role role) {
        jdbc.update("UPDATE users SET role = :role, updated_at = now() WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("role", role.name()));
    }

    /**
     * Hard-deletes a user. Foreign keys with ON DELETE CASCADE remove every row the user owns
     * (preferences, companion settings, and later documents, attempts, goals...).
     */
    public void deleteById(UUID id) {
        jdbc.update("DELETE FROM users WHERE id = :id", new MapSqlParameterSource("id", id));
    }
}
