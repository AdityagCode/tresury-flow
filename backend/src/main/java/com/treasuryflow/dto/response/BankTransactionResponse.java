package com.treasuryflow.dto.response;

import com.treasuryflow.enums.TransactionStatus;

import java.time.Instant;

/** The bank's result for a payment. Leaves out the account balance, which employees may not see. */
public record BankTransactionResponse(TransactionStatus status, String bankRef, String failureReason,
                                      Instant processedAt) {
}
