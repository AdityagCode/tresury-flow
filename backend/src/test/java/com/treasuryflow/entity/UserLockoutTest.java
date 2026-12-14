package com.treasuryflow.entity;

import com.treasuryflow.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class UserLockoutTest {

    private static final int MAX_ATTEMPTS = 3;
    private static final Duration LOCK = Duration.ofMinutes(15);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 10, 0);

    private User user;

    @BeforeEach
    void setUp() {
        user = User.create("Ravi", "ravi@test", "hash", Role.EMPLOYEE, null);
    }

    @Test
    void failuresBelowTheLimitOnlyCount() {
        assertThat(user.registerFailedLogin(MAX_ATTEMPTS, LOCK, NOW)).isFalse();
        assertThat(user.registerFailedLogin(MAX_ATTEMPTS, LOCK, NOW)).isFalse();

        assertThat(user.getFailedLoginAttempts()).isEqualTo(2);
        assertThat(user.isLockedAt(NOW)).isFalse();
    }

    @Test
    void reachingTheLimitLocksForTheLockDurationAndResetsTheCount() {
        user.registerFailedLogin(MAX_ATTEMPTS, LOCK, NOW);
        user.registerFailedLogin(MAX_ATTEMPTS, LOCK, NOW);

        assertThat(user.registerFailedLogin(MAX_ATTEMPTS, LOCK, NOW)).isTrue();
        assertThat(user.getLockedUntil()).isEqualTo(NOW.plus(LOCK));
        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.isLockedAt(NOW.plusMinutes(14))).isTrue();
        assertThat(user.isLockedAt(NOW.plus(LOCK))).isFalse();
    }

    @Test
    void successfulLoginClearsCountAndLock() {
        user.registerFailedLogin(MAX_ATTEMPTS, LOCK, NOW);

        user.registerSuccessfulLogin();

        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getLockedUntil()).isNull();
    }
}
