package com.smartstudy.common.jdbc;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

/**
 * A tiny, safe helper for queries with optional filters (Builder pattern).
 *
 * <p>It only ever appends <strong>fixed SQL fragments written by us</strong>, and binds every value
 * as a named parameter. User input never becomes part of the SQL text. Sorting accepts only
 * column names from an allow-list.
 *
 * <pre>{@code
 * SqlBuilder q = new SqlBuilder("SELECT * FROM questions WHERE 1=1")
 *     .and("subject_id = :subjectId", "subjectId", subjectId)   // skipped if subjectId is null
 *     .orderBy(sort, Set.of("created_at", "marks"), "created_at DESC");
 * }</pre>
 */
public final class SqlBuilder {

    private final StringBuilder sql;
    private final MapSqlParameterSource params = new MapSqlParameterSource();
    private final List<String> conditions = new ArrayList<>();
    private String orderBy = "";
    private String limit = "";

    public SqlBuilder(String baseSql) {
        this.sql = new StringBuilder(baseSql);
    }

    /** Adds "AND fragment" and binds the value, but only when the value is not null. */
    public SqlBuilder and(String fragment, String paramName, Object value) {
        if (value != null) {
            conditions.add(fragment);
            params.addValue(paramName, value);
        }
        return this;
    }

    /** Adds a condition that is always present, e.g. the ownership filter. */
    public SqlBuilder andAlways(String fragment, String paramName, Object value) {
        conditions.add(fragment);
        params.addValue(paramName, value);
        return this;
    }

    /**
     * Sets ORDER BY from a user-provided "column,direction" string. Unknown columns fall back to the default,
     * so a malicious sort parameter can never inject SQL.
     */
    public SqlBuilder orderBy(String requested, Set<String> allowedColumns, String defaultOrder) {
        String order = defaultOrder;
        if (requested != null && !requested.isBlank()) {
            String[] parts = requested.split(",");
            String column = parts[0].trim();
            boolean desc = parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc");
            if (allowedColumns.contains(column)) {
                order = column + (desc ? " DESC" : " ASC");
            }
        }
        this.orderBy = " ORDER BY " + order;
        return this;
    }

    public SqlBuilder page(int page, int size) {
        params.addValue("limit", size);
        params.addValue("offset", (long) page * size);
        this.limit = " LIMIT :limit OFFSET :offset";
        return this;
    }

    public String sql() {
        StringBuilder full = new StringBuilder(sql);
        conditions.forEach(c -> full.append(" AND ").append(c));
        return full.append(orderBy).append(limit).toString();
    }

    /** SQL for counting all matching rows (no ordering or paging). */
    public String countSql() {
        StringBuilder full = new StringBuilder("SELECT count(*) FROM (").append(sql);
        conditions.forEach(c -> full.append(" AND ").append(c));
        return full.append(") AS counted").toString();
    }

    public MapSqlParameterSource params() {
        return params;
    }
}
