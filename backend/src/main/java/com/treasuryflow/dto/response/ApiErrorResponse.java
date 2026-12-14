package com.treasuryflow.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Map;

/**
 * The body of every error response. {@code fieldErrors} appears only for validation failures,
 * {@code details} only when the error carries structured data (for example failed risk checks).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors,
        Object details) {

    public static ApiErrorResponse of(HttpStatus status, String message, String path,
                                      Map<String, String> fieldErrors) {
        return new ApiErrorResponse(Instant.now(), status.value(), status.name(), message, path, fieldErrors, null);
    }

    public static ApiErrorResponse withDetails(HttpStatus status, String message, String path, Object details) {
        return new ApiErrorResponse(Instant.now(), status.value(), status.name(), message, path, null, details);
    }
}
