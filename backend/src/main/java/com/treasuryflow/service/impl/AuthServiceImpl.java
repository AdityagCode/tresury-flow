package com.treasuryflow.service.impl;

import com.treasuryflow.config.SecurityProperties;
import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.dto.AuthSession;
import com.treasuryflow.dto.request.LoginRequest;
import com.treasuryflow.dto.response.AuthResponse;
import com.treasuryflow.dto.response.UserResponse;
import com.treasuryflow.entity.RefreshToken;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.AuditAction;
import com.treasuryflow.exception.AccountLockedException;
import com.treasuryflow.exception.AuthenticationFailedException;
import com.treasuryflow.exception.InvalidTokenException;
import com.treasuryflow.exception.ResourceNotFoundException;
import com.treasuryflow.mapper.UserMapper;
import com.treasuryflow.repository.RefreshTokenRepository;
import com.treasuryflow.repository.UserRepository;
import com.treasuryflow.security.JwtService;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.service.AuthService;
import com.treasuryflow.util.SecureTokens;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

@Service
public class AuthServiceImpl implements AuthService {

    private static final String ACCOUNT_DISABLED = "Account is disabled";
    private static final String REFRESH_TOKEN_MISSING = "Refresh token is missing";
    private static final String REFRESH_TOKEN_INVALID = "Refresh token is invalid or expired";
    private static final String DETAIL_EMAIL = "email";
    private static final String DETAIL_REASON = "reason";

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final UserMapper userMapper;
    private final Clock clock;
    private final int maxFailedAttempts;
    private final Duration lockDuration;
    private final Duration refreshTokenTtl;

    public AuthServiceImpl(UserRepository userRepository,
                           RefreshTokenRepository refreshTokenRepository,
                           PasswordEncoder passwordEncoder,
                           JwtService jwtService,
                           AuditService auditService,
                           UserMapper userMapper,
                           SecurityProperties properties,
                           Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.userMapper = userMapper;
        this.clock = clock;
        this.maxFailedAttempts = properties.login().maxFailedAttempts();
        this.lockDuration = properties.login().lockDuration();
        this.refreshTokenTtl = properties.jwt().refreshTokenTtl();
    }

    // Failed logins still commit, so the attempt counter, lock and audit entry are kept.
    @Override
    @Transactional(noRollbackFor = {AuthenticationFailedException.class, AccountLockedException.class})
    public AuthSession login(LoginRequest request, String ipAddress) {
        User user = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> unknownEmail(request.email(), ipAddress));
        LocalDateTime now = now();

        if (user.isLockedAt(now)) {
            auditService.record(AuditEvent.forUser(AuditAction.LOGIN_BLOCKED_LOCKED, user.getId(), ipAddress));
            throw new AccountLockedException();
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw wrongPassword(user, now, ipAddress);
        }
        if (!user.isActive()) {
            auditService.record(AuditEvent.forUser(AuditAction.LOGIN_FAILED, user.getId(), ipAddress,
                    Map.of(DETAIL_REASON, "ACCOUNT_DISABLED")));
            throw new AuthenticationFailedException(ACCOUNT_DISABLED);
        }

        user.registerSuccessfulLogin();
        auditService.record(AuditEvent.forUser(AuditAction.LOGIN_SUCCESS, user.getId(), ipAddress));
        return startSession(user, now);
    }

    // A reused token revokes every session of the user; that revocation must commit.
    @Override
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public AuthSession refresh(String refreshToken, String ipAddress) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidTokenException(REFRESH_TOKEN_MISSING);
        }
        RefreshToken stored = refreshTokenRepository.findByTokenHash(SecureTokens.sha256(refreshToken))
                .orElseThrow(() -> new InvalidTokenException(REFRESH_TOKEN_INVALID));
        User user = stored.getUser();
        LocalDateTime now = now();

        if (stored.isRevoked()) {
            refreshTokenRepository.revokeAllForUser(user.getId());
            auditService.record(AuditEvent.forUser(AuditAction.REFRESH_TOKEN_REUSED, user.getId(), ipAddress));
            throw new InvalidTokenException(REFRESH_TOKEN_INVALID);
        }
        if (!stored.isUsableAt(now) || !user.isActive()) {
            stored.revoke();
            throw new InvalidTokenException(REFRESH_TOKEN_INVALID);
        }

        stored.revoke();
        return startSession(user, now);
    }

    @Override
    @Transactional
    public void logout(String refreshToken, String ipAddress) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(SecureTokens.sha256(refreshToken))
                .filter(token -> !token.isRevoked())
                .ifPresent(token -> {
                    token.revoke();
                    auditService.record(AuditEvent.forUser(AuditAction.LOGOUT, token.getUser().getId(), ipAddress));
                });
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        return userRepository.findById(userId)
                .map(userMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }

    private AuthSession startSession(User user, LocalDateTime now) {
        String refreshToken = SecureTokens.newToken();
        refreshTokenRepository.save(
                RefreshToken.issue(user, SecureTokens.sha256(refreshToken), now.plus(refreshTokenTtl)));

        AuthResponse response = AuthResponse.bearer(
                jwtService.generateAccessToken(user),
                jwtService.getAccessTokenTtl().toSeconds(),
                userMapper.toResponse(user));
        return new AuthSession(response, refreshToken, refreshTokenTtl);
    }

    private AuthenticationFailedException unknownEmail(String email, String ipAddress) {
        auditService.record(new AuditEvent(AuditAction.LOGIN_FAILED, null, null, null,
                Map.of(DETAIL_EMAIL, email, DETAIL_REASON, "UNKNOWN_EMAIL"), ipAddress));
        return AuthenticationFailedException.invalidCredentials();
    }

    private AuthenticationFailedException wrongPassword(User user, LocalDateTime now, String ipAddress) {
        boolean lockedNow = user.registerFailedLogin(maxFailedAttempts, lockDuration, now);
        auditService.record(AuditEvent.forUser(AuditAction.LOGIN_FAILED, user.getId(), ipAddress,
                Map.of(DETAIL_REASON, "WRONG_PASSWORD")));
        if (lockedNow) {
            auditService.record(AuditEvent.forUser(AuditAction.ACCOUNT_LOCKED, user.getId(), ipAddress,
                    Map.of("lockedUntil", user.getLockedUntil().toString())));
        }
        return AuthenticationFailedException.invalidCredentials();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
