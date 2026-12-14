package com.treasuryflow.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReportsIT extends IntegrationTest {

    @Test
    void dashboardShowsAccountsOnlyToRolesThatMaySeeBalances() throws Exception {
        mvc.perform(as(tokenFor(RAVI), get("/api/dashboard/summary"))).andExpect(status().isForbidden());

        mvc.perform(as(tokenFor(APPROVER_1_LAKH), get("/api/dashboard/summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentsByStatus.length()").value(8))
                .andExpect(jsonPath("$.accounts").doesNotExist());

        mvc.perform(as(tokenFor(FINANCE), get("/api/dashboard/summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts.length()").value(3));
    }

    @Test
    void auditLogAndTransactionsAreForAdminsAndFinanceManagers() throws Exception {
        for (String user : List.of(RAVI, APPROVER_5_LAKH)) {
            String token = tokenFor(user);
            mvc.perform(as(token, get("/api/audit-logs"))).andExpect(status().isForbidden());
            mvc.perform(as(token, get("/api/transactions"))).andExpect(status().isForbidden());
        }
        String finance = tokenFor(FINANCE);
        mvc.perform(as(finance, get("/api/audit-logs"))).andExpect(status().isOk());
        mvc.perform(as(finance, get("/api/transactions"))).andExpect(status().isOk());
    }

    @Test
    void auditLogRecordsWhoDidEachStepOfAPayment() throws Exception {
        long id = paymentAwaitingApproval(uniqueAmount(11_000));

        JsonNode entries = read(mvc.perform(as(tokenFor(ADMIN), get("/api/audit-logs")
                        .param("entityType", "PAYMENT").param("entityId", String.valueOf(id))
                        .param("sort", "createdAt,asc")))
                .andExpect(status().isOk()).andReturn()).get("content");

        List<String> steps = new ArrayList<>();
        entries.forEach(entry -> steps.add(entry.get("action").asText() + " by " + entry.at("/user/name").asText()));
        assertThat(steps).containsExactly("PAYMENT_CREATED by Ravi Kumar", "PAYMENT_FORWARDED by Farah Khan");
    }
}
