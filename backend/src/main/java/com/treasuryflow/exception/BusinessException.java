package com.treasuryflow.exception;

/**
 * Base class for expected business-rule failures. The global exception handler
 * (added with the REST layer) maps each subclass to an HTTP status.
 */
public abstract class BusinessException extends RuntimeException {

    protected BusinessException(String message) {
        super(message);
    }
}
