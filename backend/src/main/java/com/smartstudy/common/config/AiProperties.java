package com.smartstudy.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed view of the {@code ai.*} settings. The API key is never logged or returned by any endpoint. */
@ConfigurationProperties("ai")
public record AiProperties(
        String provider,
        String apiKey,
        String baseUrl,
        String modelPrimary,
        String modelFast,
        int timeoutSeconds,
        long dailyTokenLimitPerUser,
        long globalDailyTokenLimit,
        int requestsPerMinute,
        double costPerMillionInputUsd,
        double costPerMillionOutputUsd) {

    /** AI counts as configured only when a real provider is chosen, a key is present and models are set. */
    public boolean isConfigured() {
        boolean knownProvider = "anthropic".equalsIgnoreCase(provider) || "openai".equalsIgnoreCase(provider);
        return knownProvider && notBlank(apiKey) && notBlank(modelPrimary) && notBlank(modelFast);
    }

    public String providerName() {
        return provider == null || provider.isBlank() ? "none" : provider.toLowerCase();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
