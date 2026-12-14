package com.treasuryflow.exception;

import org.springframework.http.HttpStatus;

/**
 * The user's role allows the action in general, but a business rule forbids it here:
 * approving their own request, or an amount above their approval limit.
 */
public class ForbiddenOperationException extends BusinessException {

    public ForbiddenOperationException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
