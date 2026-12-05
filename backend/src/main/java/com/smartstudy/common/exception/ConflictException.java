package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/**
 * The request conflicts with the current state: a duplicate (e.g. email already registered)
 * or an optimistic-locking version mismatch ({@code CONFLICT_VERSION}).
 */
public class ConflictException extends AppException {
    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }

    public static ConflictException versionMismatch() {
        return new ConflictException("CONFLICT_VERSION",
                "Someone (maybe you, in another tab) changed this in the meantime. Reload and try again.");
    }
}
