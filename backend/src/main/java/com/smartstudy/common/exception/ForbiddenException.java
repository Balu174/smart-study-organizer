package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/** The user is signed in but is not allowed to do this (for example, a student calling an admin action). */
public class ForbiddenException extends AppException {
    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }
}
