package com.smartstudy.system;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Result of {@code GET /api/system/status}. Students get only the statuses; admins also get the
 * technical details (versions, pool, models). Never contains secrets.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SystemStatus(Database database, Ai ai, CodeRunner codeRunner, Storage storage, boolean demoData,
                           Details details) {

    public record Database(String status, String version, String latestMigration) {}

    public record Ai(String status, String provider, String modelPrimary, String modelFast) {}

    public record CodeRunner(String status, String type) {}

    public record Storage(String status) {}

    /** Admin-only extras. */
    public record Details(Integer poolActive, Integer poolIdle, Integer poolTotal, Long seededTracks,
                          Long users) {}
}
