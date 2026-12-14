package com.treasuryflow.security;

import com.treasuryflow.config.SecurityProperties;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Builds the refresh-token cookie. It is httpOnly (no JavaScript access), SameSite=Strict
 * (not sent on cross-site requests, which protects the refresh and logout endpoints from
 * CSRF), and only sent to {@code /api/auth}.
 */
@Component
public class RefreshTokenCookies {

    public static final String COOKIE_NAME = "tf_refresh";
    private static final String COOKIE_PATH = "/api/auth";
    private static final String SAME_SITE = "Strict";

    private final boolean secure;

    public RefreshTokenCookies(SecurityProperties properties) {
        this.secure = properties.refreshCookie().secure();
    }

    public ResponseCookie create(String refreshToken, Duration maxAge) {
        return base(refreshToken).maxAge(maxAge).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(SAME_SITE)
                .path(COOKIE_PATH);
    }
}
