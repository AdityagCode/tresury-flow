package com.treasuryflow.dto.response;

/** Returned on login and refresh. The refresh token travels separately, in an httpOnly cookie. */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserResponse user) {

    private static final String BEARER = "Bearer";

    public static AuthResponse bearer(String accessToken, long expiresInSeconds, UserResponse user) {
        return new AuthResponse(accessToken, BEARER, expiresInSeconds, user);
    }
}
