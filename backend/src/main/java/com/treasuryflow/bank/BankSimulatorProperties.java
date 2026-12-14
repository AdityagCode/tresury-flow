package com.treasuryflow.bank;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** Settings under {@code app.bank-simulator}. */
@Validated
@ConfigurationProperties(prefix = "app.bank-simulator")
public record BankSimulatorProperties(
        @DecimalMin("0.0") @DecimalMax("1.0") double failureRate,
        @NotNull Duration minDelay,
        @NotNull Duration maxDelay) {
}
