package com.treasuryflow.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.ZoneId;

/** Settings under {@code app.business}. */
@Validated
@ConfigurationProperties(prefix = "app.business")
public record BusinessProperties(
        /* The zone whose midnight starts a new business day, for example for daily limits. */
        @NotNull ZoneId timeZone) {
}
