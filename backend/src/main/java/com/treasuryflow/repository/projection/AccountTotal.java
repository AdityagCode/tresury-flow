package com.treasuryflow.repository.projection;

import java.math.BigDecimal;

/** Total amount of payments from one account. */
public record AccountTotal(Long accountId, BigDecimal total) {
}
