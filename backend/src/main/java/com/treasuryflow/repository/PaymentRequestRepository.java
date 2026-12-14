package com.treasuryflow.repository;

import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, Long> {

    Optional<PaymentRequest> findByCreatedByIdAndIdempotencyKey(Long createdById, String idempotencyKey);

    Page<PaymentRequest> findByCreatedById(Long createdById, Pageable pageable);

    Page<PaymentRequest> findByStatus(PaymentStatus status, Pageable pageable);

    /** Used by the duplicate risk rule: same vendor and amount since a point in time. */
    @Query("""
            select case when count(p) > 0 then true else false end
            from PaymentRequest p
            where p.vendor.id = :vendorId
              and p.amount = :amount
              and p.createdAt >= :since
              and p.status not in :ignoredStatuses
              and (:excludeId is null or p.id <> :excludeId)
            """)
    boolean existsSimilarSince(@Param("vendorId") Long vendorId,
                               @Param("amount") BigDecimal amount,
                               @Param("since") LocalDateTime since,
                               @Param("ignoredStatuses") Collection<PaymentStatus> ignoredStatuses,
                               @Param("excludeId") Long excludeId);

    /** Used by the daily limit rule: total committed from an account in a time range. */
    @Query("""
            select coalesce(sum(p.amount), 0) from PaymentRequest p
            where p.sourceAccount.id = :accountId
              and p.createdAt >= :from and p.createdAt < :to
              and p.status in :countedStatuses
            """)
    BigDecimal sumAmountForAccountBetween(@Param("accountId") Long accountId,
                                          @Param("from") LocalDateTime from,
                                          @Param("to") LocalDateTime to,
                                          @Param("countedStatuses") Collection<PaymentStatus> countedStatuses);
}
