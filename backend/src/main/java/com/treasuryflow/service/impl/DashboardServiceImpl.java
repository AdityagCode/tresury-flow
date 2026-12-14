package com.treasuryflow.service.impl;

import com.treasuryflow.dto.response.DashboardSummaryResponse;
import com.treasuryflow.dto.response.DashboardSummaryResponse.AccountPosition;
import com.treasuryflow.dto.response.DashboardSummaryResponse.StatusCount;
import com.treasuryflow.dto.response.DashboardSummaryResponse.Today;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.enums.Role;
import com.treasuryflow.enums.TransactionStatus;
import com.treasuryflow.repository.BankAccountRepository;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.repository.PaymentTransactionRepository;
import com.treasuryflow.repository.RiskCheckResultRepository;
import com.treasuryflow.repository.projection.AccountTotal;
import com.treasuryflow.repository.projection.StatusTotal;
import com.treasuryflow.repository.projection.TransactionTotal;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.DashboardService;
import com.treasuryflow.util.BusinessCalendar;
import com.treasuryflow.util.UtcRange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private static final Set<Role> ROLES_SEEING_BALANCES = EnumSet.of(Role.ADMIN, Role.FINANCE_MANAGER);
    private static final Set<PaymentStatus> AWAITING_DECISION =
            EnumSet.of(PaymentStatus.PENDING_REVIEW, PaymentStatus.PENDING_APPROVAL);

    private final PaymentRequestRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final RiskCheckResultRepository riskResultRepository;
    private final BankAccountRepository bankAccountRepository;
    private final BusinessCalendar calendar;

    @Override
    @Transactional(readOnly = true)
    public DashboardSummaryResponse summary(AuthenticatedUser viewer) {
        LocalDate businessDate = calendar.today();
        UtcRange today = calendar.day(businessDate);
        return new DashboardSummaryResponse(
                businessDate,
                paymentsByStatus(),
                riskResultRepository.countFlaggedPaymentsIn(AWAITING_DECISION),
                todaysActivity(today),
                ROLES_SEEING_BALANCES.contains(viewer.role()) ? accountPositions(today) : null);
    }

    /** Every status in lifecycle order, including those with no payments. */
    private List<StatusCount> paymentsByStatus() {
        Map<PaymentStatus, StatusTotal> totals = paymentRepository.totalsByStatus().stream()
                .collect(Collectors.toMap(StatusTotal::status, Function.identity()));
        return Arrays.stream(PaymentStatus.values())
                .map(status -> {
                    StatusTotal total = totals.get(status);
                    return total == null
                            ? new StatusCount(status, 0, BigDecimal.ZERO)
                            : new StatusCount(status, total.count(), total.total());
                })
                .toList();
    }

    private Today todaysActivity(UtcRange today) {
        Map<TransactionStatus, TransactionTotal> outcomes = transactionRepository
                .totalsByStatusBetween(today.startInclusive(), today.endExclusive()).stream()
                .collect(Collectors.toMap(TransactionTotal::status, Function.identity()));
        TransactionTotal paid = outcomes.get(TransactionStatus.SUCCESS);
        TransactionTotal failed = outcomes.get(TransactionStatus.FAILED);
        return new Today(
                paymentRepository.countCreatedBetween(today.startInclusive(), today.endExclusive()),
                paid == null ? 0 : paid.count(),
                paid == null ? BigDecimal.ZERO : paid.total(),
                failed == null ? 0 : failed.count());
    }

    private List<AccountPosition> accountPositions(UtcRange today) {
        Map<Long, BigDecimal> committedToday = paymentRepository
                .totalsByAccountBetween(today.startInclusive(), today.endExclusive(), PaymentStatus.activeStatuses())
                .stream()
                .collect(Collectors.toMap(AccountTotal::accountId, AccountTotal::total));
        return bankAccountRepository.findByActiveTrueOrderByAccountNameAsc().stream()
                .map(account -> position(account, committedToday.getOrDefault(account.getId(), BigDecimal.ZERO)))
                .toList();
    }

    private static AccountPosition position(BankAccount account, BigDecimal committedToday) {
        BigDecimal remaining = account.getDailyLimit().subtract(committedToday).max(BigDecimal.ZERO);
        return new AccountPosition(
                account.getId(),
                account.getAccountName(),
                account.getBankName(),
                account.getCurrency(),
                account.getBalance(),
                account.getReservedAmount(),
                account.getAvailableBalance(),
                account.getDailyLimit(),
                committedToday,
                remaining);
    }
}
