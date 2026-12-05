package com.smartstudy.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed view of the {@code code-runner.*} settings (Judge0). */
@ConfigurationProperties("code-runner")
public record CodeRunnerProperties(String type, String judge0Url, String judge0ApiKey) {

    public boolean isConfigured() {
        return "judge0".equalsIgnoreCase(type) && judge0Url != null && !judge0Url.isBlank();
    }
}
