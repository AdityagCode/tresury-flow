package com.treasuryflow.repository.projection;

import com.treasuryflow.enums.TransactionStatus;

import java.math.BigDecimal;

/** Number and total amount of bank transactions with one outcome. */
public record TransactionTotal(TransactionStatus status, Long count, BigDecimal total) {
}
