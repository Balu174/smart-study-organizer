package com.smartstudy.common.exception;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Builds RFC 7807 {@link ProblemDetail} objects in one consistent shape:
 * {@code type, title, status, detail, code, errors[], traceId}.
 * Used by the exception handler and by the security entry points (401/403).
 */
public final class ProblemFactory {

    private static final String TYPE_BASE = "https://smartstudy.local/problems/";

    private ProblemFactory() {}

    public static ProblemDetail create(HttpStatus status, String code, String title, String detail) {
        return create(status, code, title, detail, List.of());
    }

    public static ProblemDetail create(HttpStatus status, String code, String title, String detail,
                                       List<ValidationException.FieldError> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(TYPE_BASE + code.toLowerCase(Locale.ROOT).replace('_', '-')));
        problem.setTitle(title);
        problem.setProperty("code", code);
        if (!errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        String traceId = MDC.get("traceId");
        if (traceId != null) {
            problem.setProperty("traceId", traceId);
        }
        return problem;
    }
}
