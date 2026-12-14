package com.treasuryflow.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base class for expected business-rule failures. Each subclass picks its HTTP status,
 * and {@link GlobalExceptionHandler} turns it into the standard error response.
 */
@Getter
public abstract class BusinessException extends RuntimeException {

    private final HttpStatus status;

    protected BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
}
