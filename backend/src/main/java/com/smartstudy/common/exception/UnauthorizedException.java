package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/** Wrong credentials or not signed in. */
public class UnauthorizedException extends AppException {
    public UnauthorizedException(String code, String message) {
        super(HttpStatus.UNAUTHORIZED, code, message);
    }
}
