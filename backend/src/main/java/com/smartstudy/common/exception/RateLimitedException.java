package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/** Too many attempts in a short time (e.g. failed logins). */
public class RateLimitedException extends AppException {
    public RateLimitedException(String code, String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, code, message);
    }
}
