package com.treasuryflow.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.treasuryflow.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The numbers on the dashboard. {@code accounts} is left out for roles that may not see balances.
 *
 * @param flaggedAwaitingDecision payments still awaiting review or approval with a failed risk check
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DashboardSummaryResponse(
        LocalDate businessDate,
        List<StatusCount> paymentsByStatus,
        long flaggedAwaitingDecision,
        Today today,
        List<AccountPosition> accounts) {

    public record StatusCount(PaymentStatus status, long count, BigDecimal totalAmount) {
    }

    /** Activity on the current business day. */
    public record Today(long paymentsCreated, long paymentsCompleted, BigDecimal amountPaid, long paymentsFailed) {
    }

    /**
     * @param committedToday payments created today from this account that are still going ahead,
     *                       the figure the daily limit is checked against
     */
    public record AccountPosition(
            Long id,
            String accountName,
            String bankName,
            String currency,
            BigDecimal balance,
            BigDecimal reservedAmount,
            BigDecimal availableBalance,
            BigDecimal dailyLimit,
            BigDecimal committedToday,
            BigDecimal remainingToday) {
    }
}
