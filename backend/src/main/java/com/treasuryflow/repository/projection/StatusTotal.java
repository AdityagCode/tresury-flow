package com.treasuryflow.repository.projection;

import com.treasuryflow.enums.PaymentStatus;

import java.math.BigDecimal;

/** Number and total amount of payments in one status. */
public record StatusTotal(PaymentStatus status, Long count, BigDecimal total) {
}
