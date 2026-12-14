package com.treasuryflow.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentFlowIT extends IntegrationTest {

    private static final Duration BANK_TIMEOUT = Duration.ofSeconds(10);

    @Test
    void approvedPaymentIsPaidByTheBankAndTheBalanceDebited() throws Exception {
        BigDecimal balanceBefore = balanceOf(HDFC_OPERATING);
        BigDecimal reservedBefore = reservedOn(HDFC_OPERATING);
        BigDecimal amount = uniqueAmount(150_000);
        long id = paymentAwaitingApproval(amount);

        approve(tokenFor(APPROVER_5_LAKH), id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvedBy.name").value("Priya Iyer"));

        String ravi = tokenFor(RAVI);
        await().atMost(BANK_TIMEOUT).until(() -> payment(ravi, id).get("status").asText().equals("COMPLETED"));

        JsonNode paid = payment(ravi, id);
        assertThat(statusesIn(paid.get("history")))
                .containsExactly("PENDING_REVIEW", "PENDING_APPROVAL", "APPROVED", "PROCESSING", "COMPLETED");
        assertThat(paid.at("/bankTransactions/0/status").asText()).isEqualTo("SUCCESS");
        assertThat(paid.at("/bankTransactions/0/bankRef").asText()).startsWith("SIMBANK");
        assertThat(balanceOf(HDFC_OPERATING)).isEqualByComparingTo(balanceBefore.subtract(amount));
        assertThat(reservedOn(HDFC_OPERATING)).isEqualByComparingTo(reservedBefore);
    }

    @Test
    void retryingWithTheSameIdempotencyKeyReturnsTheSamePayment() throws Exception {
        String ravi = tokenFor(RAVI);
        String key = UUID.randomUUID().toString();
        BigDecimal amount = uniqueAmount(2_000);

        long id = read(create(ravi, CLOUDNINE, ICICI_PAYROLL, amount, key)
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();

        create(ravi, CLOUDNINE, ICICI_PAYROLL, amount, key)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        create(ravi, CLOUDNINE, ICICI_PAYROLL, amount.add(BigDecimal.ONE), key)
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void paymentToABlocklistedVendorIsRefusedAndNothingIsSaved() throws Exception {
        int paymentsBefore = count("SELECT COUNT(*) FROM payment_requests");
        int blockedBefore = count("SELECT COUNT(*) FROM audit_logs WHERE action = 'PAYMENT_BLOCKED'");

        create(tokenFor(RAVI), BLOCKLISTED_VENDOR, HDFC_OPERATING, uniqueAmount(1_000))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details[0].ruleCode").value("BLOCKLIST"))
                .andExpect(jsonPath("$.details[0].passed").value(false));

        assertThat(count("SELECT COUNT(*) FROM payment_requests")).isEqualTo(paymentsBefore);
        assertThat(count("SELECT COUNT(*) FROM audit_logs WHERE action = 'PAYMENT_BLOCKED'")).isEqualTo(blockedBefore + 1);
    }

    @Test
    void paymentAboveTheAvailableBalanceIsRefused() throws Exception {
        create(tokenFor(RAVI), XYZ_SOFTWARE, HDFC_OPERATING, uniqueAmount(3_000_000))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details[?(@.ruleCode == 'INSUFFICIENT_BALANCE')]").exists());
    }

    @Test
    void sameVendorAndAmountTwiceIsFlaggedForTheReviewerNotBlocked() throws Exception {
        String ravi = tokenFor(RAVI);
        BigDecimal amount = uniqueAmount(3_000);
        createdPayment(ravi, CLOUDNINE, ICICI_PAYROLL, amount);

        long second = createdPayment(ravi, CLOUDNINE, ICICI_PAYROLL, amount);

        JsonNode duplicateCheck = checkNamed(payment(ravi, second), "DUPLICATE");
        assertThat(duplicateCheck.get("passed").asBoolean()).isFalse();
        assertThat(duplicateCheck.get("action").asText()).isEqualTo("FLAG");
    }

    @Test
    void employeesOnlySeeTheirOwnPayments() throws Exception {
        long ravisPayment = createdPayment(tokenFor(RAVI), CLOUDNINE, ICICI_PAYROLL, uniqueAmount(4_000));
        String neha = tokenFor(NEHA);

        mvc.perform(as(neha, get("/api/payments/{id}", ravisPayment))).andExpect(status().isNotFound());
        mvc.perform(as(neha, post("/api/payments/{id}/cancel", ravisPayment))).andExpect(status().isNotFound());
        JsonNode list = read(mvc.perform(as(neha, get("/api/payments").param("size", "100")))
                .andExpect(status().isOk()).andReturn());
        list.get("content").forEach(row -> assertThat(row.get("createdByName").asText()).isEqualTo("Neha Sharma"));
    }

    @Test
    void ownerCanCancelOnlyBeforeReview() throws Exception {
        String ravi = tokenFor(RAVI);
        long pending = createdPayment(ravi, CLOUDNINE, ICICI_PAYROLL, uniqueAmount(5_000));
        mvc.perform(as(ravi, post("/api/payments/{id}/cancel", pending)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        long forwarded = paymentAwaitingApproval(uniqueAmount(5_000));
        mvc.perform(as(ravi, post("/api/payments/{id}/cancel", forwarded))).andExpect(status().isConflict());
    }

    @Test
    void financeManagerMustGiveRemarksToReject() throws Exception {
        long id = createdPayment(tokenFor(RAVI), CLOUDNINE, ICICI_PAYROLL, uniqueAmount(6_000));
        String finance = tokenFor(FINANCE);

        review(finance, id, "REJECT", null).andExpect(status().isBadRequest());
        review(finance, id, "REJECT", "Invoice does not match the purchase order")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Invoice does not match the purchase order"));
    }

    private int count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private static List<String> statusesIn(JsonNode history) {
        List<String> statuses = new ArrayList<>();
        history.forEach(entry -> statuses.add(entry.get("toStatus").asText()));
        return statuses;
    }

    private static JsonNode checkNamed(JsonNode payment, String ruleCode) {
        for (JsonNode check : payment.get("riskChecks")) {
            if (check.get("ruleCode").asText().equals(ruleCode)) {
                return check;
            }
        }
        throw new AssertionError("No " + ruleCode + " check in " + payment.get("riskChecks"));
    }
}
