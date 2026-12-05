package com.smartstudy.common.jdbc;

import com.smartstudy.common.exception.ConflictException;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

/**
 * Common helpers for every JDBC repository (Template / inheritance example).
 *
 * <p>{@code T} is the domain type this repository maps rows to, and {@code ID} is the type of its
 * primary key. Subclasses supply a {@link RowMapper} that turns one SQL row into one {@code T}.
 * Every query goes through {@link NamedParameterJdbcTemplate}, which uses PreparedStatements: values
 * are always <em>bound</em> as parameters, never glued into the SQL text, so SQL injection is impossible.
 *
 * @param <T>  domain type
 * @param <ID> primary-key type
 */
public abstract class BaseJdbcRepository<T, ID> {

    protected final NamedParameterJdbcTemplate jdbc;
    private final RowMapper<T> rowMapper;

    protected BaseJdbcRepository(NamedParameterJdbcTemplate jdbc, RowMapper<T> rowMapper) {
        this.jdbc = jdbc;
        this.rowMapper = rowMapper;
    }

    protected RowMapper<T> rowMapper() {
        return rowMapper;
    }

    /** Runs a query expected to return zero or one row. */
    protected Optional<T> queryOne(String sql, SqlParameterSource params) {
        List<T> rows = jdbc.query(sql, params, rowMapper);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
    }

    protected Optional<T> queryOne(String sql, Map<String, ?> params) {
        return queryOne(sql, new MapSqlParameterSource(params));
    }

    protected List<T> queryList(String sql, SqlParameterSource params) {
        return jdbc.query(sql, params, rowMapper);
    }

    protected List<T> queryList(String sql, Map<String, ?> params) {
        return queryList(sql, new MapSqlParameterSource(params));
    }

    protected long count(String sql, SqlParameterSource params) {
        Long n = jdbc.queryForObject(sql, params, Long.class);
        return n == null ? 0 : n;
    }

    /**
     * Executes an UPDATE that includes {@code AND version = :version} (optimistic locking).
     * If no row changed, someone else updated the row first, so we report a conflict instead of
     * silently overwriting their change.
     */
    protected void updateWithVersion(String sql, SqlParameterSource params) {
        int updated = jdbc.update(sql, params);
        if (updated == 0) {
            throw ConflictException.versionMismatch();
        }
    }

    // ---------- small, null-safe column readers used by RowMappers ----------

    protected static UUID uuid(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, UUID.class);
    }

    protected static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toInstant();
    }

    protected static Integer nullableInt(ResultSet rs, String column) throws SQLException {
        int v = rs.getInt(column);
        return rs.wasNull() ? null : v;
    }

    protected static List<String> textArray(ResultSet rs, String column) throws SQLException {
        Array array = rs.getArray(column);
        if (array == null) {
            return List.of();
        }
        return List.of((String[]) array.getArray());
    }

    protected static Timestamp ts(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }
}
