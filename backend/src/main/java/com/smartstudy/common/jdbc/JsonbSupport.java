package com.smartstudy.common.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import org.postgresql.util.PGobject;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Converts between Java objects and PostgreSQL {@code jsonb} columns.
 *
 * <p>PostgreSQL needs to be told a parameter is jsonb, so we wrap the JSON text in a {@link PGobject}
 * with type "jsonb". Reading works the other way round: we read the column as a string and let
 * Jackson turn it into the Java type we want.
 */
@Component
public class JsonbSupport {

    private final JsonMapper mapper;

    public JsonbSupport(JsonMapper mapper) {
        this.mapper = mapper;
    }

    /** Wraps a Java value as a jsonb parameter (null stays null). */
    public PGobject toJsonb(Object value) {
        if (value == null) {
            return null;
        }
        try {
            PGobject pg = new PGobject();
            pg.setType("jsonb");
            pg.setValue(mapper.writeValueAsString(value));
            return pg;
        } catch (SQLException e) {
            throw new IllegalStateException("Could not build jsonb value", e);
        }
    }

    public <V> V read(ResultSet rs, String column, Class<V> type) throws SQLException {
        String json = rs.getString(column);
        return json == null ? null : mapper.readValue(json, type);
    }

    public <V> V read(ResultSet rs, String column, TypeReference<V> type) throws SQLException {
        String json = rs.getString(column);
        return json == null ? null : mapper.readValue(json, type);
    }

    public String write(Object value) {
        return mapper.writeValueAsString(value);
    }
}
