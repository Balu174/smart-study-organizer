package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Root of the application's exception hierarchy.
 *
 * <p>Every subclass carries an HTTP status and a stable machine-readable {@code code}
 * (for example {@code NOT_FOUND}). {@link GlobalExceptionHandler} turns any AppException
 * into an RFC 7807 {@code ProblemDetail} response, so controllers never build error JSON by hand.
 */
public abstract class AppException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected AppException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    protected AppException(HttpStatus status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    /** Short human title shown in the ProblemDetail "title" field. */
    public String getTitle() {
        return status.getReasonPhrase();
    }
}
