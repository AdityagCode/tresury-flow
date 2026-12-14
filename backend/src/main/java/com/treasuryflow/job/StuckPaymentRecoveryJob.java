package com.treasuryflow.job;

import com.treasuryflow.config.PaymentProcessingProperties;
import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.repository.PaymentRequestRepository;
import com.treasuryflow.service.PaymentProcessingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Finishes payments whose processing was cut short: an approval event lost in a restart, or a
 * bank call that never got an answer. Processing is idempotent, so retrying is always safe.
 */
@Slf4j
@Component
public class StuckPaymentRecoveryJob {

    private static final Set<PaymentStatus> IN_FLIGHT = EnumSet.of(PaymentStatus.APPROVED, PaymentStatus.PROCESSING);

    private final PaymentRequestRepository paymentRepository;
    private final PaymentProcessingService processingService;
    private final Duration stuckAfter;
    private final Clock clock;

    public StuckPaymentRecoveryJob(PaymentRequestRepository paymentRepository,
                                   PaymentProcessingService processingService,
                                   PaymentProcessingProperties properties,
                                   Clock clock) {
        this.paymentRepository = paymentRepository;
        this.processingService = processingService;
        this.stuckAfter = properties.recovery().stuckAfter();
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.payments.recovery.interval}",
            initialDelayString = "${app.payments.recovery.interval}")
    public void recoverStuckPayments() {
        LocalDateTime cutoff = LocalDateTime.ofInstant(clock.instant().minus(stuckAfter), ZoneOffset.UTC);
        List<Long> stuck = paymentRepository.findIdsInStatusesNotUpdatedSince(IN_FLIGHT, cutoff);
        if (stuck.isEmpty()) {
            return;
        }
        log.info("Retrying {} payment(s) stuck in processing: {}", stuck.size(), stuck);
        for (Long paymentId : stuck) {
            try {
                processingService.process(paymentId);
            } catch (RuntimeException ex) {
                log.error("Recovery of payment {} failed; will try again next run", paymentId, ex);
            }
        }
    }
}
