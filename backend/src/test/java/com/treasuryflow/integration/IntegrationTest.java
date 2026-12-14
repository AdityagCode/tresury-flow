package com.treasuryflow.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.treasuryflow.security.RefreshTokenCookies;
import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base for tests that drive the real application over HTTP (MockMvc) against the MySQL test database.
 * All integration test classes share one Spring context, so the database is rebuilt once per run;
 * each test makes its own payments and checks changes, never absolute totals.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CleanTestDatabase.class)
abstract class IntegrationTest {

    static final String PASSWORD = "Password@123";

    static final String ADMIN = "admin@treasuryflow.test";
    static final String RAVI = "ravi@treasuryflow.test";
    static final String NEHA = "neha@treasuryflow.test";
    static final String FINANCE = "finance@treasuryflow.test";
    static final String APPROVER_1_LAKH = "approver1@treasuryflow.test";
    static final String APPROVER_5_LAKH = "approver2@treasuryflow.test";

    static final long XYZ_SOFTWARE = 1;
    static final long CLOUDNINE = 2;
    static final long BLOCKLISTED_VENDOR = 5;
    static final long HDFC_OPERATING = 1;
    static final long ICICI_PAYROLL = 2;

    /** Distinct amounts keep tests from tripping the duplicate check on one another's payments. */
    private static final AtomicInteger PAISE = new AtomicInteger(1);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    /** An amount near {@code rupees}, different from every other amount this run uses. */
    static BigDecimal uniqueAmount(long rupees) {
        return BigDecimal.valueOf(rupees).add(BigDecimal.valueOf(PAISE.getAndIncrement(), 2));
    }

    // ---- authentication ----

    MvcResult login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("email", email, "password", password))))
                .andReturn();
    }

    String tokenFor(String email) throws Exception {
        MvcResult result = login(email, PASSWORD);
        if (result.getResponse().getStatus() != 200) {
            throw new IllegalStateException("Login failed for " + email + ": " + result.getResponse().getContentAsString());
        }
        return read(result).get("accessToken").asText();
    }

    /** The refresh cookie the response set, read from its Set-Cookie header. */
    static Cookie refreshCookie(MvcResult result) {
        String header = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        String prefix = RefreshTokenCookies.COOKIE_NAME + "=";
        if (header == null || !header.startsWith(prefix)) {
            throw new IllegalStateException("No refresh cookie in: " + header);
        }
        return new Cookie(RefreshTokenCookies.COOKIE_NAME, header.substring(prefix.length(), header.indexOf(';')));
    }

    static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token);
    }

    // ---- payment steps ----

    ResultActions create(String token, long vendorId, long accountId, BigDecimal amount) throws Exception {
        return create(token, vendorId, accountId, amount, UUID.randomUUID().toString());
    }

    ResultActions create(String token, long vendorId, long accountId, BigDecimal amount, String idempotencyKey)
            throws Exception {
        return mvc.perform(as(token, post("/api/payments")).header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("vendorId", vendorId, "sourceAccountId", accountId,
                        "amount", amount, "purpose", "Integration test payment"))));
    }

    long createdPayment(String token, long vendorId, long accountId, BigDecimal amount) throws Exception {
        MvcResult result = create(token, vendorId, accountId, amount).andExpect(status().isCreated()).andReturn();
        return read(result).get("id").asLong();
    }

    ResultActions review(String token, long paymentId, String decision, String remarks) throws Exception {
        Map<String, Object> request = remarks == null
                ? Map.of("decision", decision)
                : Map.of("decision", decision, "remarks", remarks);
        return mvc.perform(as(token, post("/api/payments/{id}/review", paymentId))
                .contentType(MediaType.APPLICATION_JSON).content(body(request)));
    }

    ResultActions approve(String token, long paymentId) throws Exception {
        return mvc.perform(as(token, post("/api/payments/{id}/approve", paymentId)));
    }

    ResultActions reject(String token, long paymentId, String reason) throws Exception {
        Map<String, Object> request = reason == null ? Map.of() : Map.of("reason", reason);
        return mvc.perform(as(token, post("/api/payments/{id}/reject", paymentId))
                .contentType(MediaType.APPLICATION_JSON).content(body(request)));
    }

    /** Created by Ravi and forwarded by the Finance Manager: ready for an approver. */
    long paymentAwaitingApproval(BigDecimal amount) throws Exception {
        long id = createdPayment(tokenFor(RAVI), XYZ_SOFTWARE, HDFC_OPERATING, amount);
        review(tokenFor(FINANCE), id, "FORWARD", null).andExpect(status().isOk());
        return id;
    }

    JsonNode payment(String token, long paymentId) throws Exception {
        return read(mvc.perform(as(token, get("/api/payments/{id}", paymentId)))
                .andExpect(status().isOk()).andReturn());
    }

    // ---- data helpers ----

    BigDecimal balanceOf(long accountId) {
        return jdbc.queryForObject("SELECT balance FROM bank_accounts WHERE id = ?", BigDecimal.class, accountId);
    }

    BigDecimal reservedOn(long accountId) {
        return jdbc.queryForObject("SELECT reserved_amount FROM bank_accounts WHERE id = ?", BigDecimal.class, accountId);
    }

    /** Adds a user with the demo password; used where a test changes a user it must not share. */
    void addUser(String fullName, String email, String role) {
        jdbc.update("""
                INSERT INTO users (full_name, email, password_hash, role)
                SELECT ?, ?, password_hash, ? FROM users WHERE email = ?
                """, fullName, email, role, RAVI);
    }

    JsonNode read(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString());
    }

    String body(Object value) throws Exception {
        return json.writeValueAsString(value);
    }
}
