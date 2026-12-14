package com.treasuryflow.job;

import com.treasuryflow.config.PaymentProcessingProperties;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.service.PaymentProcessingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StuckPaymentRecoveryJobTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private PaymentRequestRepository paymentRepository;
    @Mock
    private PaymentProcessingService processingService;

    private StuckPaymentRecoveryJob job;

    @BeforeEach
    void setUp() {
        PaymentProcessingProperties properties = new PaymentProcessingProperties(
                new PaymentProcessingProperties.Processing(4),
                new PaymentProcessingProperties.Recovery(Duration.ofSeconds(30), Duration.ofMinutes(2)));
        job = new StuckPaymentRecoveryJob(paymentRepository, processingService, properties, CLOCK);
    }

    @Test
    void retriesApprovedAndProcessingPaymentsUntouchedForLongerThanTheThreshold() {
        when(paymentRepository.findIdsInStatusesNotUpdatedSince(any(), any())).thenReturn(List.of(7L, 9L));

        job.recoverStuckPayments();

        verify(paymentRepository).findIdsInStatusesNotUpdatedSince(
                eq(EnumSet.of(PaymentStatus.APPROVED, PaymentStatus.PROCESSING)),
                eq(LocalDateTime.of(2026, 12, 14, 9, 58)));
        verify(processingService).process(7L);
        verify(processingService).process(9L);
    }

    @Test
    void oneFailureDoesNotStopTheOthers() {
        when(paymentRepository.findIdsInStatusesNotUpdatedSince(any(), any())).thenReturn(List.of(7L, 9L));
        doThrow(new IllegalStateException("boom")).when(processingService).process(7L);

        job.recoverStuckPayments();

        verify(processingService).process(9L);
    }

    @Test
    void doesNothingWhenNothingIsStuck() {
        when(paymentRepository.findIdsInStatusesNotUpdatedSince(any(), any())).thenReturn(List.of());

        job.recoverStuckPayments();

        verifyNoInteractions(processingService);
    }
}
