package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/** A feature that is planned for a later phase. The UI shows "Coming later" instead of a broken button. */
public class ComingLaterException extends AppException {
    public ComingLaterException(String message) {
        super(HttpStatus.NOT_IMPLEMENTED, "COMING_LATER", message);
    }

    @Override
    public String getTitle() {
        return "Coming later";
    }
}
