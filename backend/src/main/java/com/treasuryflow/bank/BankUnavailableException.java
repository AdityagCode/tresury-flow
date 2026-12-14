package com.treasuryflow.bank;

/** The bank could not be reached or did not answer. Nothing is known about the transfer. */
public class BankUnavailableException extends RuntimeException {

    public BankUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
