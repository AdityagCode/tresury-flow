package com.treasuryflow.support;

import com.treasuryflow.config.SecurityProperties;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.Role;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

/** Shared builders for unit tests. */
public final class TestData {

    public static final String JWT_SECRET = "unit-test-secret-that-is-comfortably-longer-than-32-bytes";
    public static final int MAX_FAILED_ATTEMPTS = 3;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    public static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(15);
    public static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);

    private TestData() {
    }

    public static SecurityProperties securityProperties() {
        return securityProperties(JWT_SECRET);
    }

    public static SecurityProperties securityProperties(String jwtSecret) {
        return new SecurityProperties(
                new SecurityProperties.Jwt(jwtSecret, "treasuryflow", ACCESS_TOKEN_TTL, REFRESH_TOKEN_TTL),
                new SecurityProperties.Login(MAX_FAILED_ATTEMPTS, LOCK_DURATION),
                new SecurityProperties.RefreshCookie(false),
                new SecurityProperties.Cors(List.of("http://localhost:5173")));
    }

    /** A user with an id, as if loaded from the database. */
    public static User user(long id, Role role, String passwordHash) {
        BigDecimal limit = role == Role.APPROVER ? new BigDecimal("100000.00") : null;
        User user = User.create("User " + id, "user" + id + "@treasuryflow.test", passwordHash, role, limit);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
