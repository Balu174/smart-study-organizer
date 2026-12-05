package com.smartstudy.system;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Prints one clear, secret-free line when the app has started, so a beginner can see what is connected. */
@Component
public class StartupSummary {

    private static final Logger log = LoggerFactory.getLogger(StartupSummary.class);

    private final SystemStatusService statusService;

    public StartupSummary(SystemStatusService statusService) {
        this.statusService = statusService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logSummary() {
        SystemStatus s = statusService.status(true);
        String db = "UP".equals(s.database().status())
                ? "connected (" + s.database().version() + ", migration " + s.database().latestMigration() + ")"
                : "NOT connected - check DB_URL / DB_USERNAME / DB_PASSWORD in .env";
        String ai = "CONFIGURED".equals(s.ai().status())
                ? "configured (" + s.ai().provider() + ")"
                : "not configured - AI features disabled, everything else works";
        String runner = "CONFIGURED".equals(s.codeRunner().status()) ? "Judge0 configured" : "not configured";
        log.info("Database: {} · AI: {} · Code runner: {} · Storage: {} · Demo data: {}",
                db, ai, runner, s.storage().status().toLowerCase(), s.demoData() ? "on" : "off");
    }
}
