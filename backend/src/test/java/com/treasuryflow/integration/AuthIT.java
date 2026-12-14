package com.treasuryflow.integration;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIT extends IntegrationTest {

    @Test
    void loginReturnsAnAccessTokenAndAnHttpOnlyRefreshCookie() throws Exception {
        MvcResult result = login(RAVI, PASSWORD);

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(read(result).get("accessToken").asText()).isNotBlank();
        assertThat(read(result).at("/user/role").asText()).isEqualTo("EMPLOYEE");
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .contains("HttpOnly", "SameSite=Strict", "Path=/api/auth");
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        MvcResult wrongPassword = login(NEHA, "not-the-password");
        MvcResult unknownEmail = login("nobody@treasuryflow.test", "not-the-password");

        assertThat(wrongPassword.getResponse().getStatus()).isEqualTo(401);
        assertThat(unknownEmail.getResponse().getStatus()).isEqualTo(401);
        assertThat(read(wrongPassword).get("message")).isEqualTo(read(unknownEmail).get("message"));
    }

    @Test
    void requestsWithoutAValidTokenAreRejected() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(as("not-a-real-token", get("/api/auth/me"))).andExpect(status().isUnauthorized());
    }

    @Test
    void currentUserComesFromTheToken() throws Exception {
        mvc.perform(as(tokenFor(APPROVER_1_LAKH), get("/api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(APPROVER_1_LAKH))
                .andExpect(jsonPath("$.approvalLimit").value(100000.00));
    }

    @Test
    void onlyAdminsCanUseAdminEndpoints() throws Exception {
        mvc.perform(as(tokenFor(RAVI), get("/api/admin/users"))).andExpect(status().isForbidden());
        mvc.perform(as(tokenFor(FINANCE), get("/api/admin/risk-rules"))).andExpect(status().isForbidden());
        mvc.perform(as(tokenFor(ADMIN), get("/api/admin/users"))).andExpect(status().isOk());
    }

    @Test
    void refreshRotatesTheTokenAndReusingAnOldOneRevokesTheSession() throws Exception {
        Cookie first = refreshCookie(login(RAVI, PASSWORD));

        MvcResult refreshed = mvc.perform(post("/api/auth/refresh").cookie(first))
                .andExpect(status().isOk()).andReturn();
        Cookie second = refreshCookie(refreshed);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        // Replaying the old token looks like theft, so the newer one stops working too.
        mvc.perform(post("/api/auth/refresh").cookie(first)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").cookie(second)).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheRefreshToken() throws Exception {
        Cookie cookie = refreshCookie(login(NEHA, PASSWORD));

        mvc.perform(post("/api/auth/logout").cookie(cookie)).andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/refresh").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    void fiveWrongPasswordsLockTheAccount() throws Exception {
        String email = "lockout@treasuryflow.test";
        addUser("Lockout Test", email, "EMPLOYEE");

        for (int attempt = 1; attempt <= 5; attempt++) {
            assertThat(login(email, "wrong-" + attempt).getResponse().getStatus()).isEqualTo(401);
        }

        assertThat(login(email, PASSWORD).getResponse().getStatus()).isEqualTo(423);
        Integer locks = jdbc.queryForObject("""
                SELECT COUNT(*) FROM audit_logs a JOIN users u ON u.id = a.user_id
                WHERE u.email = ? AND a.action = 'ACCOUNT_LOCKED'
                """, Integer.class, email);
        assertThat(locks).isEqualTo(1);
    }
}
