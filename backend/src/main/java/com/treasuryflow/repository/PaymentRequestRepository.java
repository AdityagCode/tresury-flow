package com.treasuryflow.repository;

import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRequestRepository
        extends JpaRepository<PaymentRequest, Long>, JpaSpecificationExecutor<PaymentRequest> {

    /** Loads the related rows a list shows in the same query, avoiding one query per payment. */
    @Override
    @EntityGraph(attributePaths = {"vendor", "sourceAccount", "createdBy"})
    Page<PaymentRequest> findAll(Specification<PaymentRequest> spec, Pageable pageable);

    Optional<PaymentRequest> findByCreatedByIdAndIdempotencyKey(Long createdById, String idempotencyKey);

    /** Used by the recovery job: payments in the given statuses that have not changed since {@code cutoff}. */
    @Query("select p.id from PaymentRequest p where p.status in :statuses and p.updatedAt < :cutoff order by p.id")
    List<Long> findIdsInStatusesNotUpdatedSince(@Param("statuses") Collection<PaymentStatus> statuses,
                                                @Param("cutoff") LocalDateTime cutoff);

    /** Used by the duplicate risk rule: same vendor and amount, in one of the given statuses, since a time. */
    @Query("""
            select case when count(p) > 0 then true else false end
            from PaymentRequest p
            where p.vendor.id = :vendorId
              and p.amount = :amount
              and p.createdAt >= :since
              and p.status in :statuses
            """)
    boolean existsSimilarSince(@Param("vendorId") Long vendorId,
                               @Param("amount") BigDecimal amount,
                               @Param("since") LocalDateTime since,
                               @Param("statuses") Collection<PaymentStatus> statuses);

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
