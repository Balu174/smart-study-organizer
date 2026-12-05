package com.smartstudy.common.exception;

import org.springframework.http.HttpStatus;

/** Uploading or reading a stored file failed, or the file was rejected. */
public class StorageException extends AppException {
    public StorageException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public StorageException(String message, Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_ERROR", message, cause);
    }
}
