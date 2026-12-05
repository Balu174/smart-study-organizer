package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/** Reading a document failed (corrupt PDF, scanned document, AI output unusable...). */
public class ExtractionFailedException extends AppException {
    public ExtractionFailedException(String code, String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, code, message);
    }
}
