package com.treasuryflow.service;

import com.treasuryflow.dto.AuthSession;
import com.treasuryflow.dto.request.LoginRequest;
import com.treasuryflow.dto.response.UserResponse;
import com.treasuryflow.exception.AccountLockedException;
import com.treasuryflow.exception.AuthenticationFailedException;
import com.treasuryflow.exception.InvalidTokenException;

public interface AuthService {

    /**
     * Checks the credentials and starts a session.
     *
     * @throws AuthenticationFailedException for a wrong email or password, or a disabled account
     * @throws AccountLockedException        while the account is locked after too many failures
     */
    AuthSession login(LoginRequest request, String ipAddress);

    /**
     * Exchanges a refresh token for a new access token and a new refresh token.
     * The old refresh token stops working. Presenting an already-used token revokes
     * every session of that user, because it means the token was copied.
     *
     * @throws InvalidTokenException if the token is missing, unknown, expired or already used
     */
    AuthSession refresh(String refreshToken, String ipAddress);

    /** Ends the session the refresh token belongs to. Unknown or missing tokens are ignored. */
    void logout(String refreshToken, String ipAddress);

    UserResponse getCurrentUser(Long userId);
}
