package com.treasuryflow.risk;

import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.Vendor;

import java.math.BigDecimal;
import java.time.Instant;

/** The facts a risk rule judges: a proposed payment, before it is saved. */
public record RiskContext(Vendor vendor, BankAccount sourceAccount, BigDecimal amount, Instant now) {
}
