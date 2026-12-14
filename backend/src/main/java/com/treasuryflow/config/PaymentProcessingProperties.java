package com.treasuryflow.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** Settings under {@code app.payments}. */
@Validated
@ConfigurationProperties(prefix = "app.payments")
public record PaymentProcessingProperties(@Valid @NotNull Processing processing, @Valid @NotNull Recovery recovery) {

    public record Processing(@Min(1) int threads) {
    }

    /**
     * @param interval   how often the recovery job runs
     * @param stuckAfter how long a payment may sit in APPROVED or PROCESSING before the job retries it;
     *                   must be longer than the bank normally takes
     */
    public record Recovery(@NotNull Duration interval, @NotNull Duration stuckAfter) {
    }
}
