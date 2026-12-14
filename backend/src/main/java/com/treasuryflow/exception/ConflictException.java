package com.treasuryflow.exception;

import org.springframework.http.HttpStatus;

/** The request is valid but clashes with the record's current state. */
public class ConflictException extends BusinessException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
