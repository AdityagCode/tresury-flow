package com.treasuryflow.exception;

import org.springframework.http.HttpStatus;

/** Input that passes field validation but breaks a rule spanning several fields or records. */
public class InvalidRequestException extends BusinessException {

    public InvalidRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
