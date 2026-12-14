package com.treasuryflow.security;

import com.treasuryflow.entity.User;
import com.treasuryflow.enums.Role;
import com.treasuryflow.exception.InvalidTokenException;
import com.treasuryflow.support.TestData;
import io.jsonwebtoken.security.WeakKeyException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final Instant ISSUED_AT = Instant.parse("2026-12-14T10:00:00Z");

    private final User approver = TestData.user(5L, Role.APPROVER, "hash");
    private final JwtService jwtService = serviceAt(ISSUED_AT);

    @Test
    void tokenCarriesUserIdEmailAndRole() {
        String token = jwtService.generateAccessToken(approver);

        AuthenticatedUser parsed = jwtService.parseAccessToken(token);

        assertThat(parsed.id()).isEqualTo(5L);
        assertThat(parsed.email()).isEqualTo(approver.getEmail());
        assertThat(parsed.role()).isEqualTo(Role.APPROVER);
    }

    @Test
    void tokenIsValidUntilItsLifetimeEnds() {
        String token = jwtService.generateAccessToken(approver);
        Instant justBeforeExpiry = ISSUED_AT.plus(TestData.ACCESS_TOKEN_TTL).minusSeconds(1);

        assertThat(serviceAt(justBeforeExpiry).parseAccessToken(token).id()).isEqualTo(5L);
    }

    @Test
    void expiredTokenIsRejected() {
        String token = jwtService.generateAccessToken(approver);
        Instant afterExpiry = ISSUED_AT.plus(TestData.ACCESS_TOKEN_TTL).plusSeconds(1);

        assertThatThrownBy(() -> serviceAt(afterExpiry).parseAccessToken(token))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtService.generateAccessToken(approver);
        String[] parts = token.split("\\.");
        // Swap the payload for one claiming the ADMIN role, keeping the original signature.
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"5\",\"iss\":\"treasuryflow\",\"role\":\"ADMIN\",\"exp\":9999999999}".getBytes());
        String forged = parts[0] + "." + forgedPayload + "." + parts[2];

        assertThatThrownBy(() -> jwtService.parseAccessToken(forged))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtService otherService = new JwtService(
                TestData.securityProperties("a-completely-different-secret-also-over-32-bytes"),
                Clock.fixed(ISSUED_AT, ZoneOffset.UTC));
        String foreignToken = otherService.generateAccessToken(approver);

        assertThatThrownBy(() -> jwtService.parseAccessToken(foreignToken))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void garbageIsRejected() {
        assertThatThrownBy(() -> jwtService.parseAccessToken("not-a-jwt"))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void shortSecretIsRefusedAtStartup() {
        assertThatThrownBy(() -> new JwtService(TestData.securityProperties("too-short"), Clock.systemUTC()))
                .isInstanceOf(WeakKeyException.class);
    }

    @Test
    void missingSecretFallsBackToARandomKey() {
        JwtService devService = new JwtService(TestData.securityProperties(""), Clock.systemUTC());

        String token = devService.generateAccessToken(approver);

        assertThat(devService.parseAccessToken(token).id()).isEqualTo(5L);
    }

    private static JwtService serviceAt(Instant instant) {
        return new JwtService(TestData.securityProperties(), Clock.fixed(instant, ZoneOffset.UTC));
    }
}
