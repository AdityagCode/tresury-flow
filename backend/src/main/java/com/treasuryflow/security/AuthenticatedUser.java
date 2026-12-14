package com.treasuryflow.security;

import com.treasuryflow.enums.Role;

/**
 * The logged-in user, rebuilt from the access token on every request without a database call.
 * Controllers receive it with {@code @AuthenticationPrincipal}.
 */
public record AuthenticatedUser(Long id, String email, Role role) {

    public boolean hasRole(Role expected) {
        return role == expected;
    }
}
