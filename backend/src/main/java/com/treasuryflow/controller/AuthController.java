package com.treasuryflow.controller;

import com.treasuryflow.dto.AuthSession;
import com.treasuryflow.dto.request.LoginRequest;
import com.treasuryflow.dto.response.AuthResponse;
import com.treasuryflow.dto.response.UserResponse;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.security.RefreshTokenCookies;
import com.treasuryflow.service.AuthService;
import com.treasuryflow.util.ClientIp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenCookies refreshTokenCookies;

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest httpRequest) {
        return withRefreshCookie(authService.login(request, ClientIp.of(httpRequest)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = RefreshTokenCookies.COOKIE_NAME, required = false) String refreshToken,
            HttpServletRequest httpRequest) {
        return withRefreshCookie(authService.refresh(refreshToken, ClientIp.of(httpRequest)));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshTokenCookies.COOKIE_NAME, required = false) String refreshToken,
            HttpServletRequest httpRequest) {
        authService.logout(refreshToken, ClientIp.of(httpRequest));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.clear().toString())
                .build();
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
        return authService.getCurrentUser(user.id());
    }

    private ResponseEntity<AuthResponse> withRefreshCookie(AuthSession session) {
        String cookie = refreshTokenCookies.create(session.refreshToken(), session.refreshTokenTtl()).toString();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie)
                .body(session.response());
    }
}
