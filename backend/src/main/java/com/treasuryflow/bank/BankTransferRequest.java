package com.treasuryflow.bank;

import java.math.BigDecimal;

/**
 * An instruction to the bank. {@code reference} is the payment's reference number; the bank
 * treats it as an idempotency key, so sending the same reference again returns the first result.
 */
public record BankTransferRequest(
        String reference,
        BigDecimal amount,
        String currency,
        String fromAccountNumber,
        String toAccountNumber,
        String toIfscCode) {
}
