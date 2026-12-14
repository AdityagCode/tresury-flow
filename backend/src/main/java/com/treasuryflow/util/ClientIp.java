package com.treasuryflow.util;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The caller's IP address, for the audit log. Uses the connection's address only:
 * X-Forwarded-For can be set by any client, so it is not trusted without a known proxy.
 */
public final class ClientIp {

    private ClientIp() {
    }

    public static String of(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
