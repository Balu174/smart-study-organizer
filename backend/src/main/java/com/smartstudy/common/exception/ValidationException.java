package com.smartstudy.common.exception;

import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * A business-rule validation failure that Bean Validation annotations cannot express
 * (for example "password must not equal your email"). Optionally carries field errors.
 */
public class ValidationException extends AppException {

    private final List<FieldError> fieldErrors;

    public ValidationException(String message) {
        this(message, List.of());
    }

    public ValidationException(String message, List<FieldError> fieldErrors) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public static ValidationException forField(String field, String message) {
        return new ValidationException(message, List.of(new FieldError(field, message)));
    }

    public List<FieldError> getFieldErrors() {
        return fieldErrors;
    }

    @Override
    public String getTitle() {
        return "Some fields need attention";
    }

    /** One problem with one input field. */
    public record FieldError(String field, String message) {}
}
