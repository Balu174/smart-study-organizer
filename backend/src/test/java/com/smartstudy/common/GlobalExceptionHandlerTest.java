package com.smartstudy.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.common.exception.AiBudgetExceededException;
import com.smartstudy.common.exception.AiUnavailableException;
import com.smartstudy.common.exception.AppException;
import com.smartstudy.common.exception.ConflictException;
import com.smartstudy.common.exception.ExtractionFailedException;
import com.smartstudy.common.exception.ForbiddenException;
import com.smartstudy.common.exception.GlobalExceptionHandler;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.RateLimitedException;
import com.smartstudy.common.exception.StorageException;
import com.smartstudy.common.exception.UnauthorizedException;
import com.smartstudy.common.exception.ValidationException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/** Every custom exception must map to the right HTTP status and stable error code. */
class GlobalExceptionHandlerTest {

    private final TestableHandler handler = new TestableHandler();

    static Stream<Arguments> mappings() {
        return Stream.of(
                Arguments.of(new NotFoundException("Document"), HttpStatus.NOT_FOUND, "NOT_FOUND"),
                Arguments.of(new ForbiddenException("no"), HttpStatus.FORBIDDEN, "FORBIDDEN"),
                Arguments.of(new ValidationException("bad"), HttpStatus.BAD_REQUEST, "VALIDATION_FAILED"),
                Arguments.of(ConflictException.versionMismatch(), HttpStatus.CONFLICT, "CONFLICT_VERSION"),
                Arguments.of(new UnauthorizedException("LOGIN_FAILED", "x"), HttpStatus.UNAUTHORIZED, "LOGIN_FAILED"),
                Arguments.of(new RateLimitedException("LOGIN_RATE_LIMITED", "x"), HttpStatus.TOO_MANY_REQUESTS,
                        "LOGIN_RATE_LIMITED"),
                Arguments.of(AiUnavailableException.notConfigured(), HttpStatus.SERVICE_UNAVAILABLE, "AI_NOT_CONFIGURED"),
                Arguments.of(new AiUnavailableException("AI_TIMEOUT", "slow"), HttpStatus.SERVICE_UNAVAILABLE, "AI_TIMEOUT"),
                Arguments.of(new AiBudgetExceededException(), HttpStatus.TOO_MANY_REQUESTS, "AI_BUDGET_EXCEEDED"),
                Arguments.of(new ExtractionFailedException("SCANNED_DOCUMENT", "x"), HttpStatus.UNPROCESSABLE_CONTENT,
                        "SCANNED_DOCUMENT"),
                Arguments.of(new StorageException(HttpStatus.BAD_REQUEST, "UPLOAD_TYPE_REJECTED", "x"),
                        HttpStatus.BAD_REQUEST, "UPLOAD_TYPE_REJECTED"));
    }

    @ParameterizedTest
    @MethodSource("mappings")
    void appExceptionsMapToStatusAndCode(AppException ex, HttpStatus status, String code) {
        ProblemDetail p = handler.app(ex);
        assertThat(p.getStatus()).isEqualTo(status.value());
        assertThat(p.getProperties()).containsEntry("code", code);
        assertThat(p.getType().toString()).startsWith("https://smartstudy.local/problems/");
        assertThat(p.getDetail()).isNotBlank();
    }

    @Test
    void validationExceptionIncludesFieldErrors() {
        ProblemDetail p = handler.app(ValidationException.forField("email", "Bad email"));
        assertThat(p.getProperties().get("errors"))
                .isEqualTo(List.of(new ValidationException.FieldError("email", "Bad email")));
    }

    @Test
    void duplicateKeyBecomesFriendlyConflict() {
        ProblemDetail p = handler.duplicate(new DuplicateKeyException("duplicate key value violates ..."));
        assertThat(p.getStatus()).isEqualTo(409);
        assertThat(p.getDetail()).doesNotContain("duplicate key");
    }

    @Test
    void unexpectedErrorsNeverLeakInternals() {
        ProblemDetail p = handler.unexpected(new IllegalStateException("SELECT secret FROM table"));
        assertThat(p.getStatus()).isEqualTo(500);
        assertThat(p.getProperties()).containsEntry("code", "INTERNAL_ERROR");
        assertThat(p.getDetail()).doesNotContain("SELECT");
    }

    @Test
    void onlyConnectionProblemsAreReportedAsDatabaseUnavailable() {
        ProblemDetail down = handler.database(new org.springframework.jdbc.CannotGetJdbcConnectionException("no connection"));
        assertThat(down.getStatus()).isEqualTo(503);
        assertThat(down.getProperties()).containsEntry("code", "DATABASE_ERROR");
        ProblemDetail bug = handler.database(new org.springframework.jdbc.BadSqlGrammarException("q", "SELECT x", new java.sql.SQLException()));
        assertThat(bug.getStatus()).isEqualTo(500);
        assertThat(bug.getProperties()).containsEntry("code", "INTERNAL_ERROR");
        assertThat(bug.getDetail()).doesNotContain("SELECT");
    }

    /** Exposes the package-private handler methods to this test. */
    static class TestableHandler extends GlobalExceptionHandler {
        ProblemDetail app(AppException ex) {
            return invoke("handleApp", AppException.class, ex);
        }

        ProblemDetail duplicate(DuplicateKeyException ex) {
            return invoke("handleDuplicate", DuplicateKeyException.class, ex);
        }

        ProblemDetail database(org.springframework.dao.DataAccessException ex) {
            return invoke("handleDatabase", org.springframework.dao.DataAccessException.class, ex);
        }

        ProblemDetail unexpected(Exception ex) {
            return invoke("handleUnexpected", Exception.class, ex);
        }

        private ProblemDetail invoke(String name, Class<?> type, Object arg) {
            try {
                var m = GlobalExceptionHandler.class.getDeclaredMethod(name, type);
                m.setAccessible(true);
                return (ProblemDetail) m.invoke(this, arg);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
