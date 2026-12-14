package com.treasuryflow.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.treasuryflow.dto.response.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Writes 401 and 403 responses raised by the security filters (before any controller runs)
 * in the same JSON shape as every other error.
 */
@Component
@RequiredArgsConstructor
public class SecurityErrorResponder {

    private static final String AUTHENTICATION_REQUIRED = "Authentication is required";
    private static final String ACCESS_DENIED = "You do not have permission to perform this action";

    private final ObjectMapper objectMapper;

    public AuthenticationEntryPoint authenticationEntryPoint() {
        return (request, response, ex) -> {
            Object tokenError = request.getAttribute(JwtAuthenticationFilter.TOKEN_ERROR_ATTRIBUTE);
            String message = tokenError != null ? tokenError.toString() : AUTHENTICATION_REQUIRED;
            write(request, response, HttpStatus.UNAUTHORIZED, message);
        };
    }

    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, ex) -> write(request, response, HttpStatus.FORBIDDEN, ACCESS_DENIED);
    }

    private void write(HttpServletRequest request, HttpServletResponse response,
                       HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(),
                ApiErrorResponse.of(status, message, request.getRequestURI(), null));
    }
}
