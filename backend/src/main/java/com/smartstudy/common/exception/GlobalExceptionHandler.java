package com.smartstudy.common.exception;

import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Converts every exception thrown by a controller into a friendly, consistent ProblemDetail response.
 *
 * <p>Why one central place? Controllers stay small, every error has the same JSON shape, and
 * internal details (SQL, stack traces) never leak to the browser.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AppException.class)
    ProblemDetail handleApp(AppException ex) {
        List<ValidationException.FieldError> errors =
                ex instanceof ValidationException ve ? ve.getFieldErrors() : List.of();
        if (ex.getStatus().is5xxServerError()) {
            log.warn("{}: {}", ex.getCode(), ex.getMessage());
        }
        return ProblemFactory.create(ex.getStatus(), ex.getCode(), ex.getTitle(), ex.getMessage(), errors);
    }

    /** {@code @Valid} on a request body failed: return every field error. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleInvalidBody(MethodArgumentNotValidException ex) {
        List<ValidationException.FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ValidationException.FieldError(fe.getField(), fe.getDefaultMessage()))
                .sorted(Comparator.comparing(ValidationException.FieldError::field))
                .toList();
        return validation(errors);
    }

    /** Validation on method parameters (e.g. {@code @Min} on a query parameter). */
    @ExceptionHandler(HandlerMethodValidationException.class)
    ProblemDetail handleInvalidParams(HandlerMethodValidationException ex) {
        List<ValidationException.FieldError> errors = ex.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream().map(err -> new ValidationException.FieldError(
                        r.getMethodParameter().getParameterName(), err.getDefaultMessage())))
                .toList();
        return validation(errors);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class, MissingServletRequestPartException.class})
    ProblemDetail handleUnreadable(Exception ex) {
        return ProblemFactory.create(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields need attention",
                "The request could not be read. Please check the values you sent.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail handleTooLarge(MaxUploadSizeExceededException ex) {
        return ProblemFactory.create(HttpStatus.CONTENT_TOO_LARGE, "UPLOAD_TOO_LARGE", "File too large",
                "That file is larger than the allowed upload size.");
    }

    /** A unique constraint was violated (e.g. two rows with the same key). */
    @ExceptionHandler(DuplicateKeyException.class)
    ProblemDetail handleDuplicate(DuplicateKeyException ex) {
        return ProblemFactory.create(HttpStatus.CONFLICT, "CONFLICT", "Already exists",
                "This already exists, so it was not added again.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail handleDenied(AccessDeniedException ex) {
        return ProblemFactory.create(HttpStatus.FORBIDDEN, "FORBIDDEN", "Not allowed",
                "You don't have permission to do this.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ProblemDetail handleNoResource(NoResourceFoundException ex) {
        return ProblemFactory.create(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found", "This page or API does not exist.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ProblemDetail handleMethod(HttpRequestMethodNotSupportedException ex) {
        return ProblemFactory.create(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "Not allowed",
                "This action is not supported here.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ProblemDetail handleMediaType(HttpMediaTypeNotSupportedException ex) {
        return ProblemFactory.create(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "VALIDATION_FAILED", "Unsupported format",
                "Please send the data as JSON.");
    }

    /**
     * Only real connection/timeout problems are reported as "couldn't reach the database" (503). Any other
     * database error (for example a bug in a query) is an internal error: saying the database is down would be untrue.
     */
    @ExceptionHandler(DataAccessException.class)
    ProblemDetail handleDatabase(DataAccessException ex) {
        if (ex instanceof org.springframework.dao.DataAccessResourceFailureException
                || ex instanceof org.springframework.dao.TransientDataAccessException) {
            log.error("Database unavailable", ex);
            return ProblemFactory.create(HttpStatus.SERVICE_UNAVAILABLE, "DATABASE_ERROR", "Database problem",
                    "We couldn't reach the database just now. Please try again in a moment.");
        }
        return handleUnexpected(ex);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return ProblemFactory.create(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong",
                "Something went wrong on our side. Please try again.");
    }

    private static ProblemDetail validation(List<ValidationException.FieldError> errors) {
        return ProblemFactory.create(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields need attention",
                "Please fix the highlighted fields.", errors);
    }
}
