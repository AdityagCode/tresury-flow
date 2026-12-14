package com.treasuryflow.bank;

/** The connection to the bank that executes payments. */
public interface BankGateway {

    /**
     * Sends a transfer and waits for the bank's decision.
     *
     * @throws BankUnavailableException if no decision was received; the caller should retry later
     */
    BankTransferResult transfer(BankTransferRequest request);
}
