package com.smartstudy.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed view of the {@code app.*} settings in application.yml (which come from .env).
 * A record keeps them immutable and easy to read.
 */
@ConfigurationProperties("app")
public record AppProperties(
        String baseUrl,
        String corsOrigins,
        String adminEmail,
        String adminPassword,
        boolean demoData,
        String demoPassword,
        String storageDir,
        int maxUploadMb,
        int rememberMeDays,
        String consentVersion,
        Login login) {

    public record Login(int maxFailures, int windowMinutes) {}
}
