package com.smartstudy.system;

import com.smartstudy.common.config.AiProperties;
import com.smartstudy.common.config.AppProperties;
import com.smartstudy.common.config.CodeRunnerProperties;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.sql.DataSource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Checks every connection the app depends on: database (JDBC), AI provider, code runner and file storage.
 * Used by the Help page, the Settings › Connections page and the startup log line.
 */
@Service
public class SystemStatusService {

    private final JdbcTemplate jdbc;
    private final DataSource dataSource;
    private final AppProperties app;
    private final AiProperties ai;
    private final com.smartstudy.ai.AiGateway gateway;
    private final CodeRunnerProperties codeRunner;

    public SystemStatusService(JdbcTemplate jdbc, DataSource dataSource, AppProperties app, AiProperties ai, com.smartstudy.ai.AiGateway gateway,
                               CodeRunnerProperties codeRunner) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
        this.app = app;
        this.ai = ai;
        this.gateway = gateway;
        this.codeRunner = codeRunner;
    }

    public SystemStatus status(boolean includeDetails) {
        SystemStatus.Database db = database(includeDetails);
        SystemStatus.Ai aiStatus = gateway.available()
                ? new SystemStatus.Ai("CONFIGURED", includeDetails ? gateway.providerName() : null,
                        includeDetails ? ai.modelPrimary() : null, includeDetails ? ai.modelFast() : null)
                : new SystemStatus.Ai("NOT_CONFIGURED", null, null, null);
        SystemStatus.CodeRunner runner = new SystemStatus.CodeRunner(
                codeRunner.isConfigured() ? "CONFIGURED" : "NOT_CONFIGURED", includeDetails ? codeRunner.type() : null);
        SystemStatus.Storage storage = new SystemStatus.Storage(storageWritable() ? "WRITABLE" : "NOT_WRITABLE");
        return new SystemStatus(db, aiStatus, runner, storage, app.demoData(),
                includeDetails && "UP".equals(db.status()) ? details() : null);
    }

    private SystemStatus.Database database(boolean includeDetails) {
        try {
            String version = jdbc.queryForObject("SHOW server_version", String.class);
            String migration = jdbc.queryForObject("""
                    SELECT version || ' - ' || description FROM flyway_schema_history
                    WHERE success ORDER BY installed_rank DESC LIMIT 1""", String.class);
            return new SystemStatus.Database("UP", includeDetails ? "PostgreSQL " + version : null,
                    includeDetails ? migration : null);
        } catch (DataAccessException e) {
            return new SystemStatus.Database("DOWN", null, null);
        }
    }

    private SystemStatus.Details details() {
        Integer active = null;
        Integer idle = null;
        Integer total = null;
        if (dataSource instanceof HikariDataSource hikari && hikari.getHikariPoolMXBean() != null) {
            HikariPoolMXBean pool = hikari.getHikariPoolMXBean();
            active = pool.getActiveConnections();
            idle = pool.getIdleConnections();
            total = pool.getTotalConnections();
        }
        Long tracks = jdbc.queryForObject("SELECT count(*) FROM skill_tracks WHERE curated", Long.class);
        Long users = jdbc.queryForObject("SELECT count(*) FROM users", Long.class);
        return new SystemStatus.Details(active, idle, total, tracks, users);
    }

    /** Storage is writable if we can create the folder and a small temporary file in it. */
    public boolean storageWritable() {
        try {
            Path dir = Paths.get(app.storageDir()).toAbsolutePath();
            Files.createDirectories(dir);
            Path probe = Files.createTempFile(dir, ".probe", ".tmp");
            Files.deleteIfExists(probe);
            return true;
        } catch (IOException | SecurityException e) {
            return false;
        }
    }
}
