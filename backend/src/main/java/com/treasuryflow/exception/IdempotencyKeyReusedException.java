package com.treasuryflow.exception;

import org.springframework.http.HttpStatus;

/** The idempotency key was already used for a payment with different details. */
public class IdempotencyKeyReusedException extends BusinessException {

    public IdempotencyKeyReusedException() {
        super(HttpStatus.UNPROCESSABLE_ENTITY,
                "This Idempotency-Key was already used for a different payment request");
    }
}
