package ke.ac.kisii.library.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import ke.ac.kisii.library.dto.response.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * Turns every failure into the contract's Error body. Nothing here exposes
 * stack traces, SQL, constraint names or rejected values.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Exceptions raised on purpose by services (404, 409, 400, ...). */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException ex) {
        if (ex.getStatus().is5xxServerError()) {
            log.warn("Request failed with {}: {}", ex.getStatus().value(), ex.getMessage(), ex);
        }
        return build(ex.getStatus(), ex.getCode(), ex.getMessage());
    }

    /** Bean Validation on request bodies and query records (MethodArgumentNotValidException is a subclass). */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ErrorResponse> handleBind(BindException ex) {
        String details = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::describe)
                .distinct()
                .sorted()
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST,
                details.isEmpty() ? "Request validation failed" : "Request validation failed: " + details);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        String details = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .distinct()
                .sorted()
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST,
                details.isEmpty() ? "Request validation failed" : "Request validation failed: " + details);
    }

    /** Malformed JSON, wrong field types, unknown enum values, missing required body. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return build(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST, "Malformed or unreadable request body");
    }

    /** For example GET /books/abc or GET /loans?status=bogus. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return build(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST,
                "Parameter '" + ex.getName() + "' has an invalid value");
    }

    /**
     * @PreAuthorize failures are thrown inside the controller call, so they reach this advice
     * and not only the security filter chain. Without this they would fall into the catch-all (500).
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "You are not allowed to do this");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(ErrorResponse.of(ErrorCode.UNAUTHORIZED, "Missing or invalid token"));
    }

    /** Safety net for unique-constraint races that slipped past the service-level checks. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation", ex);
        return build(HttpStatus.CONFLICT, ErrorCode.CONFLICT, "The request conflicts with existing data");
    }

    /** Database unreachable. */
    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class})
    public ResponseEntity<ErrorResponse> handleDatabaseDown(Exception ex) {
        log.error("Database unavailable", ex);
        return build(HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE,
                "The service is temporarily unavailable");
    }

    /**
     * Last resort. Spring's own web exceptions (unknown route, wrong method, unsupported media type)
     * already carry the right status, so they keep it; anything else is a 500 with no details.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        if (ex instanceof org.springframework.web.ErrorResponse framework) {
            HttpStatusCode status = framework.getStatusCode();
            String detail = framework.getBody().getDetail();
            return ResponseEntity.status(status)
                    .headers(framework.getHeaders())
                    .body(ErrorResponse.of(codeFor(status),
                            detail != null ? detail : "The request could not be processed"));
        }
        log.error("Unexpected error", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR, "An unexpected error occurred");
    }

    private static ResponseEntity<ErrorResponse> build(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(ErrorResponse.of(code, message));
    }

    private static String codeFor(HttpStatusCode status) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        if (resolved == null) {
            return "ERROR";
        }
        return resolved == HttpStatus.INTERNAL_SERVER_ERROR ? ErrorCode.INTERNAL_ERROR : resolved.name();
    }

    /** "title must not be blank". Rejected values are never echoed back. */
    private static String describe(FieldError error) {
        String field = error.getField();
        if (error.isBindingFailure()) {
            return field + " has an invalid value";
        }
        String message = error.getDefaultMessage() == null ? "is invalid" : error.getDefaultMessage();
        return message.startsWith(field) ? message : field + " " + message;
    }
}