package com.treasuryflow.exception;

import org.springframework.http.HttpStatus;

public class AccountLockedException extends BusinessException {

    public AccountLockedException() {
        super(HttpStatus.LOCKED, "Account is temporarily locked after too many failed logins. Try again later.");
    }
}
