package com.treasuryflow.exception;

import org.springframework.http.HttpStatus;

/** Login refused. The message never says whether the email or the password was wrong. */
public class AuthenticationFailedException extends BusinessException {

    public static final String INVALID_CREDENTIALS = "Invalid email or password";

    public AuthenticationFailedException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }

    public static AuthenticationFailedException invalidCredentials() {
        return new AuthenticationFailedException(INVALID_CREDENTIALS);
    }
}
