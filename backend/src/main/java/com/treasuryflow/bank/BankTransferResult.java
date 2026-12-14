package com.treasuryflow.bank;

/** The bank's answer: accepted with a bank reference, or rejected with a reason. */
public record BankTransferResult(boolean accepted, String bankRef, String failureReason) {

    public static BankTransferResult accepted(String bankRef) {
        return new BankTransferResult(true, bankRef, null);
    }

    public static BankTransferResult rejected(String bankRef, String failureReason) {
        return new BankTransferResult(false, bankRef, failureReason);
    }
}
