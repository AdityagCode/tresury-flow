package com.treasuryflow.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

/**
 * A company bank account. The money fields are filled only for roles allowed to see
 * balances (Admin, Finance Manager); for others they are left out of the JSON.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AccountResponse(
        Long id,
        String accountName,
        String bankName,
        String maskedAccountNumber,
        String currency,
        BigDecimal balance,
        BigDecimal reservedAmount,
        BigDecimal availableBalance,
        BigDecimal dailyLimit) {
}
