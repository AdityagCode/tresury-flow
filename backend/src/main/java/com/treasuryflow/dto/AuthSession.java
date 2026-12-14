package com.treasuryflow.dto;

import com.treasuryflow.dto.response.AuthResponse;

import java.time.Duration;

/**
 * What a successful login or refresh produces. The controller sends {@code response} as the
 * body and {@code refreshToken} as an httpOnly cookie that lives for {@code refreshTokenTtl}.
 */
public record AuthSession(AuthResponse response, String refreshToken, Duration refreshTokenTtl) {

    /** Keeps the refresh token out of logs if the session is ever printed. */
    @Override
    public String toString() {
        return "AuthSession[response=" + response + ", refreshToken=***]";
    }
}
