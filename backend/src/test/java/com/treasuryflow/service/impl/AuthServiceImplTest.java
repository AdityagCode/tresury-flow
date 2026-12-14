package com.treasuryflow.service.impl;

import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.dto.AuthSession;
import com.treasuryflow.dto.request.LoginRequest;
import com.treasuryflow.entity.RefreshToken;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.AuditAction;
import com.treasuryflow.enums.Role;
import com.treasuryflow.exception.AccountLockedException;
import com.treasuryflow.exception.AuthenticationFailedException;
import com.treasuryflow.exception.InvalidTokenException;
import com.treasuryflow.mapper.UserMapper;
import com.treasuryflow.repository.RefreshTokenRepository;
import com.treasuryflow.repository.UserRepository;
import com.treasuryflow.security.JwtService;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.support.TestData;
import com.treasuryflow.util.SecureTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final Instant NOW_INSTANT = Instant.parse("2026-12-14T10:00:00Z");
    private static final LocalDateTime NOW = LocalDateTime.ofInstant(NOW_INSTANT, ZoneOffset.UTC);
    private static final String EMAIL = "ravi@treasuryflow.test";
    private static final String PASSWORD = "Password@123";
    private static final String IP = "127.0.0.1";

    // Low strength keeps the tests fast; production uses 10.
    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder(4);
    private static final String PASSWORD_HASH = PASSWORD_ENCODER.encode(PASSWORD);

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private AuditService auditService;

    private JwtService jwtService;
    private AuthServiceImpl authService;
    private User user;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW_INSTANT, ZoneOffset.UTC);
        jwtService = new JwtService(TestData.securityProperties(), clock);
        authService = new AuthServiceImpl(userRepository, refreshTokenRepository, PASSWORD_ENCODER,
                jwtService, auditService, new UserMapper(), TestData.securityProperties(), clock);
        user = TestData.user(2L, Role.EMPLOYEE, PASSWORD_HASH);
    }

    @Nested
    class Login {

        @Test
        void correctCredentialsStartASession() {
            givenUserExists();

            AuthSession session = authService.login(new LoginRequest(EMAIL, PASSWORD), IP);

            assertThat(jwtService.parseAccessToken(session.response().accessToken()).id()).isEqualTo(2L);
            assertThat(session.response().tokenType()).isEqualTo("Bearer");
            assertThat(session.response().expiresInSeconds()).isEqualTo(TestData.ACCESS_TOKEN_TTL.toSeconds());
            assertThat(session.response().user().role()).isEqualTo(Role.EMPLOYEE);
            assertThat(session.refreshTokenTtl()).isEqualTo(TestData.REFRESH_TOKEN_TTL);
            assertThat(recordedActions()).containsExactly(AuditAction.LOGIN_SUCCESS);
        }

        @Test
        void onlyTheHashOfTheRefreshTokenIsStored() {
            givenUserExists();

            AuthSession session = authService.login(new LoginRequest(EMAIL, PASSWORD), IP);

            RefreshToken stored = savedRefreshToken();
            assertThat(stored.getTokenHash())
                    .isEqualTo(SecureTokens.sha256(session.refreshToken()))
                    .isNotEqualTo(session.refreshToken());
            assertThat(stored.getExpiresAt()).isEqualTo(NOW.plus(TestData.REFRESH_TOKEN_TTL));
        }

        @Test
        void successResetsEarlierFailures() {
            givenUserExists();
            user.registerFailedLogin(TestData.MAX_FAILED_ATTEMPTS, TestData.LOCK_DURATION, NOW);

            authService.login(new LoginRequest(EMAIL, PASSWORD), IP);

            assertThat(user.getFailedLoginAttempts()).isZero();
        }

        @Test
        void unknownEmailGivesTheSameMessageAsAWrongPassword() {
            when(userRepository.findByEmailIgnoreCase(anyString())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@test", PASSWORD), IP))
                    .isInstanceOf(AuthenticationFailedException.class)
                    .hasMessage(AuthenticationFailedException.INVALID_CREDENTIALS);

            AuditEvent event = singleAuditEvent();
            assertThat(event.action()).isEqualTo(AuditAction.LOGIN_FAILED);
            assertThat(event.userId()).isNull();
        }

        @Test
        void wrongPasswordIsCountedAndStartsNoSession() {
            givenUserExists();

            assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, "wrong"), IP))
                    .isInstanceOf(AuthenticationFailedException.class)
                    .hasMessage(AuthenticationFailedException.INVALID_CREDENTIALS);

            assertThat(user.getFailedLoginAttempts()).isEqualTo(1);
            assertThat(recordedActions()).containsExactly(AuditAction.LOGIN_FAILED);
            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        void tooManyWrongPasswordsLockTheAccount() {
            givenUserExists();

            for (int attempt = 0; attempt < TestData.MAX_FAILED_ATTEMPTS; attempt++) {
                assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, "wrong"), IP))
                        .isInstanceOf(AuthenticationFailedException.class);
            }

            assertThat(user.getLockedUntil()).isEqualTo(NOW.plus(TestData.LOCK_DURATION));
            assertThat(recordedActions()).contains(AuditAction.ACCOUNT_LOCKED);
        }

        @Test
        void lockedAccountIsRefusedEvenWithTheRightPassword() {
            givenUserExists();
            lockUser();

            assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, PASSWORD), IP))
                    .isInstanceOf(AccountLockedException.class);

            assertThat(recordedActions()).contains(AuditAction.LOGIN_BLOCKED_LOCKED);
            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        void loginWorksAgainOnceTheLockExpires() {
            givenUserExists();
            user.registerFailedLogin(1, TestData.LOCK_DURATION, NOW.minus(TestData.LOCK_DURATION).minusSeconds(1));

            AuthSession session = authService.login(new LoginRequest(EMAIL, PASSWORD), IP);

            assertThat(session.response().accessToken()).isNotBlank();
        }

        @Test
        void disabledAccountIsRefused() {
            givenUserExists();
            user.setActive(false);

            assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, PASSWORD), IP))
                    .isInstanceOf(AuthenticationFailedException.class)
                    .hasMessage("Account is disabled");

            verify(refreshTokenRepository, never()).save(any());
        }
    }

    @Nested
    class Refresh {

        private static final String RAW_TOKEN = "raw-refresh-token";

        @Test
        void validTokenIsRotated() {
            RefreshToken stored = givenStoredToken(NOW.plusDays(1));

            AuthSession session = authService.refresh(RAW_TOKEN, IP);

            assertThat(stored.isRevoked()).isTrue();
            assertThat(session.refreshToken()).isNotEqualTo(RAW_TOKEN);
            assertThat(savedRefreshToken().getTokenHash()).isEqualTo(SecureTokens.sha256(session.refreshToken()));
        }

        @Test
        void reusingAnOldTokenRevokesEverySessionOfTheUser() {
            RefreshToken stored = givenStoredToken(NOW.plusDays(1));
            stored.revoke();

            assertThatThrownBy(() -> authService.refresh(RAW_TOKEN, IP))
                    .isInstanceOf(InvalidTokenException.class);

            verify(refreshTokenRepository).revokeAllForUser(2L);
            assertThat(recordedActions()).containsExactly(AuditAction.REFRESH_TOKEN_REUSED);
        }

        @Test
        void expiredTokenIsRefused() {
            RefreshToken stored = givenStoredToken(NOW.minusSeconds(1));

            assertThatThrownBy(() -> authService.refresh(RAW_TOKEN, IP))
                    .isInstanceOf(InvalidTokenException.class);

            assertThat(stored.isRevoked()).isTrue();
            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        void tokenOfADisabledUserIsRefused() {
            givenStoredToken(NOW.plusDays(1));
            user.setActive(false);

            assertThatThrownBy(() -> authService.refresh(RAW_TOKEN, IP))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @Test
        void unknownTokenIsRefused() {
            when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.refresh(RAW_TOKEN, IP))
                    .isInstanceOf(InvalidTokenException.class);
        }

        @Test
        void missingTokenIsRefused() {
            assertThatThrownBy(() -> authService.refresh(null, IP))
                    .isInstanceOf(InvalidTokenException.class)
                    .hasMessage("Refresh token is missing");
        }

        private RefreshToken givenStoredToken(LocalDateTime expiresAt) {
            RefreshToken stored = RefreshToken.issue(user, SecureTokens.sha256(RAW_TOKEN), expiresAt);
            when(refreshTokenRepository.findByTokenHash(SecureTokens.sha256(RAW_TOKEN)))
                    .thenReturn(Optional.of(stored));
            return stored;
        }
    }

    @Nested
    class Logout {

        @Test
        void logoutRevokesTheToken() {
            RefreshToken stored = RefreshToken.issue(user, SecureTokens.sha256("token"), NOW.plusDays(1));
            when(refreshTokenRepository.findByTokenHash(SecureTokens.sha256("token"))).thenReturn(Optional.of(stored));

            authService.logout("token", IP);

            assertThat(stored.isRevoked()).isTrue();
            assertThat(recordedActions()).containsExactly(AuditAction.LOGOUT);
        }

        @Test
        void logoutWithoutATokenDoesNothing() {
            authService.logout(null, IP);

            verify(refreshTokenRepository, never()).findByTokenHash(anyString());
        }
    }

    private void givenUserExists() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
    }

    private void lockUser() {
        for (int attempt = 0; attempt < TestData.MAX_FAILED_ATTEMPTS; attempt++) {
            user.registerFailedLogin(TestData.MAX_FAILED_ATTEMPTS, TestData.LOCK_DURATION, NOW);
        }
    }

    private RefreshToken savedRefreshToken() {
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        return captor.getValue();
    }

    private List<AuditAction> recordedActions() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditService, atLeastOnce()).record(captor.capture());
        return captor.getAllValues().stream().map(AuditEvent::action).toList();
    }

    private AuditEvent singleAuditEvent() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditService).record(captor.capture());
        return captor.getValue();
    }
}
