package com.treasuryflow.service.impl;

import com.treasuryflow.config.BusinessProperties;
import com.treasuryflow.dto.response.DashboardSummaryResponse;
import com.treasuryflow.dto.response.DashboardSummaryResponse.AccountPosition;
import com.treasuryflow.dto.response.DashboardSummaryResponse.StatusCount;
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
import com.treasuryflow.support.TestData;
import com.treasuryflow.util.BusinessCalendar;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DashboardServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime IST_MIDNIGHT = LocalDateTime.of(2026, 12, 13, 18, 30);

    @Mock
    private PaymentRequestRepository paymentRepository;
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private RiskCheckResultRepository riskResultRepository;
    @Mock
    private BankAccountRepository bankAccountRepository;

    private DashboardServiceImpl dashboardService;
    private final BankAccount hdfc = TestData.account(1L);   // balance 25,00,000, daily limit 10,00,000
    private final BankAccount icici = TestData.account(2L);

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardServiceImpl(paymentRepository, transactionRepository, riskResultRepository,
                bankAccountRepository,
                new BusinessCalendar(new BusinessProperties(ZoneId.of("Asia/Kolkata")), CLOCK));

        when(paymentRepository.totalsByStatus()).thenReturn(List.of(
                new StatusTotal(PaymentStatus.COMPLETED, 4L, new BigDecimal("215548.86")),
                new StatusTotal(PaymentStatus.PENDING_REVIEW, 3L, new BigDecimal("30000.00"))));
        when(transactionRepository.totalsByStatusBetween(any(), any())).thenReturn(List.of(
                new TransactionTotal(TransactionStatus.SUCCESS, 4L, new BigDecimal("15548.86")),
                new TransactionTotal(TransactionStatus.FAILED, 1L, new BigDecimal("1872.41"))));
        when(paymentRepository.countCreatedBetween(any(), any())).thenReturn(9L);
        when(riskResultRepository.countFlaggedPaymentsIn(any())).thenReturn(2L);
        when(bankAccountRepository.findByActiveTrueOrderByAccountNameAsc()).thenReturn(List.of(hdfc, icici));
        when(paymentRepository.totalsByAccountBetween(any(), any(), any())).thenReturn(List.of(
                new AccountTotal(1L, new BigDecimal("1200000.00"))));
    }

    @Test
    void listsEveryStatusInLifecycleOrderWithZerosForEmptyOnes() {
        DashboardSummaryResponse summary = dashboardService.summary(viewer(Role.FINANCE_MANAGER));

        assertThat(summary.paymentsByStatus()).extracting(StatusCount::status)
                .containsExactly(PaymentStatus.values());
        assertThat(summary.paymentsByStatus())
                .filteredOn(count -> count.status() == PaymentStatus.COMPLETED)
                .extracting(StatusCount::count, StatusCount::totalAmount)
                .containsExactly(tuple(4L, new BigDecimal("215548.86")));
        assertThat(summary.paymentsByStatus())
                .filteredOn(count -> count.status() == PaymentStatus.FAILED)
                .extracting(StatusCount::count, StatusCount::totalAmount)
                .containsExactly(tuple(0L, BigDecimal.ZERO));
    }

    @Test
    void todayIsTheIndianBusinessDay() {
        DashboardSummaryResponse summary = dashboardService.summary(viewer(Role.ADMIN));

        assertThat(summary.businessDate()).isEqualTo(LocalDate.of(2026, 12, 14));
        verify(paymentRepository).countCreatedBetween(eq(IST_MIDNIGHT), eq(IST_MIDNIGHT.plusDays(1)));
        assertThat(summary.today().paymentsCreated()).isEqualTo(9);
        assertThat(summary.today().paymentsCompleted()).isEqualTo(4);
        assertThat(summary.today().amountPaid()).isEqualByComparingTo("15548.86");
        assertThat(summary.today().paymentsFailed()).isEqualTo(1);
        assertThat(summary.flaggedAwaitingDecision()).isEqualTo(2);
    }

    @Test
    void accountPositionsShowWhatIsLeftOfTheDailyLimit() {
        hdfc.reserve(new BigDecimal("200000.00"));

        List<AccountPosition> accounts = dashboardService.summary(viewer(Role.FINANCE_MANAGER)).accounts();

        AccountPosition first = accounts.get(0);
        assertThat(first.availableBalance()).isEqualByComparingTo("2300000.00");
        assertThat(first.committedToday()).isEqualByComparingTo("1200000.00");
        assertThat(first.remainingToday()).isZero(); // over the limit shows as nothing left, not negative
        AccountPosition second = accounts.get(1);
        assertThat(second.committedToday()).isZero();
        assertThat(second.remainingToday()).isEqualByComparingTo("1000000.00");
    }

    @Test
    void approversDoNotSeeAccountBalances() {
        DashboardSummaryResponse summary = dashboardService.summary(viewer(Role.APPROVER));

        assertThat(summary.accounts()).isNull();
        assertThat(summary.paymentsByStatus()).isNotEmpty();
    }

    @Test
    void quietDayShowsZeros() {
        when(transactionRepository.totalsByStatusBetween(any(), any())).thenReturn(List.of());

        DashboardSummaryResponse summary = dashboardService.summary(viewer(Role.ADMIN));

        assertThat(summary.today().paymentsCompleted()).isZero();
        assertThat(summary.today().amountPaid()).isZero();
        assertThat(summary.today().paymentsFailed()).isZero();
    }

    private static AuthenticatedUser viewer(Role role) {
        return new AuthenticatedUser(1L, "viewer@test", role);
    }
}
