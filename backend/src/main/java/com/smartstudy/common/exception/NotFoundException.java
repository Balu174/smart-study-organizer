package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/**
 * The record does not exist <em>or belongs to another student</em>. We deliberately use the same
 * 404 for both, so nobody can discover that someone else's record exists.
 */
public class NotFoundException extends AppException {
    public NotFoundException(String what) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", what + " was not found.");
    }

    @Override
    public String getTitle() {
        return "Not found";
    }
}
