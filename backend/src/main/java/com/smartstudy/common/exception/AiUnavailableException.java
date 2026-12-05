package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/**
 * AI is not configured ({@code AI_NOT_CONFIGURED}), timed out ({@code AI_TIMEOUT}) or the provider failed
 * ({@code AI_PROVIDER_ERROR}). Non-AI features keep working; the UI shows a calm notice.
 */
public class AiUnavailableException extends AppException {
    public AiUnavailableException(String code, String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }

    public AiUnavailableException(String code, String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, code, message, cause);
    }

    public static AiUnavailableException notConfigured() {
        return new AiUnavailableException("AI_NOT_CONFIGURED",
                "The AI tutor isn't set up yet. Everything else still works. See README › Configure AI.");
    }
}
