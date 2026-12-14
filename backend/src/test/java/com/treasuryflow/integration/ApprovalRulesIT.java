package com.treasuryflow.integration;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The approval rules: role checks at the endpoint, and the rules roles alone cannot express. */
class ApprovalRulesIT extends IntegrationTest {

    @Test
    void employeesAndFinanceManagersCannotApprove() throws Exception {
        long id = paymentAwaitingApproval(uniqueAmount(7_000));

        approve(tokenFor(RAVI), id).andExpect(status().isForbidden());
        approve(tokenFor(FINANCE), id).andExpect(status().isForbidden());

        assertThat(payment(tokenFor(FINANCE), id).get("status").asText()).isEqualTo("PENDING_APPROVAL");
    }

    @Test
    void approverCannotApproveAboveTheirLimit() throws Exception {
        BigDecimal reservedBefore = reservedOn(HDFC_OPERATING);
        long id = paymentAwaitingApproval(uniqueAmount(150_000));

        approve(tokenFor(APPROVER_1_LAKH), id)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("exceeds your approval limit")));

        assertThat(payment(tokenFor(FINANCE), id).get("status").asText()).isEqualTo("PENDING_APPROVAL");
        assertThat(reservedOn(HDFC_OPERATING)).isEqualByComparingTo(reservedBefore);
    }

    @Test
    void nobodyCanApproveARequestTheyRaised() throws Exception {
        // An employee raises a request, is then promoted to approver, and tries to approve it.
        String email = "promoted@treasuryflow.test";
        addUser("Sam Promoted", email, "EMPLOYEE");
        long id = createdPayment(tokenFor(email), CLOUDNINE, HDFC_OPERATING, uniqueAmount(8_000));
        review(tokenFor(FINANCE), id, "FORWARD", null).andExpect(status().isOk());
        jdbc.update("UPDATE users SET role = 'APPROVER', approval_limit = 500000 WHERE email = ?", email);

        approve(tokenFor(email), id)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("your own request")));
    }

    @Test
    void paymentThatWasNotReviewedIsNotOfferedToApprovers() throws Exception {
        long id = createdPayment(tokenFor(RAVI), CLOUDNINE, ICICI_PAYROLL, uniqueAmount(9_000));

        approve(tokenFor(APPROVER_5_LAKH), id).andExpect(status().isNotFound());
    }

    @Test
    void approverMustGiveAReasonToReject() throws Exception {
        long id = paymentAwaitingApproval(uniqueAmount(10_000));
        String approver = tokenFor(APPROVER_5_LAKH);

        reject(approver, id, null).andExpect(status().isBadRequest());
        reject(approver, id, "Vendor contract has expired")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Vendor contract has expired"));
    }
}
