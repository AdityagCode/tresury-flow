package com.treasuryflow.exception;

import com.treasuryflow.dto.response.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Turns every error into the same JSON shape: {@link ApiErrorResponse}. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String VALIDATION_FAILED = "Request validation failed";
    private static final String UNREADABLE_BODY = "Request body is missing or malformed";
    private static final String ACCESS_DENIED = "You do not have permission to perform this action";
    private static final String UNEXPECTED_ERROR = "An unexpected error occurred";
    private static final String CONCURRENT_UPDATE =
            "This record was changed by someone else at the same time. Reload it and try again.";
    private static final String DATA_CONFLICT = "The request conflicts with existing data";

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiErrorResponse> handleBusiness(BusinessException ex, HttpServletRequest request) {
        if (ex.getDetails() != null) {
            return ResponseEntity.status(ex.getStatus()).body(ApiErrorResponse.withDetails(
                    ex.getStatus(), ex.getMessage(), request.getRequestURI(), ex.getDetails()));
        }
        return respond(ex.getStatus(), ex.getMessage(), request, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                             HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return respond(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, request, fieldErrors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadable(HttpMessageNotReadableException ex,
                                                             HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, UNREADABLE_BODY, request, null);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingHeader(MissingRequestHeaderException ex,
                                                                HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, "Missing required header: " + ex.getHeaderName(), request, null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                               HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, "Invalid value for parameter: " + ex.getName(), request, null);
    }

    /** An unknown field in {@code ?sort=}. */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ApiErrorResponse> handleBadSortField(PropertyReferenceException ex,
                                                               HttpServletRequest request) {
        return respond(HttpStatus.BAD_REQUEST, "Cannot sort by: " + ex.getPropertyName(), request, null);
    }

    /** Two users changed the same record at once; the second save is refused by its version check. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiErrorResponse> handleConcurrentUpdate(OptimisticLockingFailureException ex,
                                                                   HttpServletRequest request) {
        return respond(HttpStatus.CONFLICT, CONCURRENT_UPDATE, request, null);
    }

    /** A database constraint caught what the services did not, for example a race on a unique key. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex,
                                                                HttpServletRequest request) {
        log.warn("Data integrity violation on {} {}: {}", request.getMethod(), request.getRequestURI(),
                ex.getMostSpecificCause().getMessage());
        return respond(HttpStatus.CONFLICT, DATA_CONFLICT, request, null);
    }

    /** Thrown by {@code @PreAuthorize} when the user's role is not allowed. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex,
                                                               HttpServletRequest request) {
        return respond(HttpStatus.FORBIDDEN, ACCESS_DENIED, request, null);
    }

    /** Unknown path (404), wrong HTTP method (405), unsupported content type (415). */
    @ExceptionHandler({NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class,
            HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<ApiErrorResponse> handleRequestMismatch(Exception ex, HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(((ErrorResponse) ex).getStatusCode().value());
        return respond(status, ex.getMessage(), request, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR, request, null);
    }

    private ResponseEntity<ApiErrorResponse> respond(HttpStatus status, String message,
                                                     HttpServletRequest request,
                                                     Map<String, String> fieldErrors) {
        ApiErrorResponse body = ApiErrorResponse.of(status, message, request.getRequestURI(), fieldErrors);
        return ResponseEntity.status(status).body(body);
    }
}
