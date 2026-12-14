package com.treasuryflow.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/** Settings under {@code app.security} in application.yml. */
@Validated
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
        @Valid @NotNull Jwt jwt,
        @Valid @NotNull Login login,
        @Valid @NotNull RefreshCookie refreshCookie,
        @Valid @NotNull Cors cors) {

    public record Jwt(
            String secret,
            @NotBlank String issuer,
            @NotNull Duration accessTokenTtl,
            @NotNull Duration refreshTokenTtl) {
    }

    public record Login(
            @Min(1) int maxFailedAttempts,
            @NotNull Duration lockDuration) {
    }

    public record RefreshCookie(boolean secure) {
    }

    public record Cors(@NotEmpty List<String> allowedOrigins) {
    }
}
