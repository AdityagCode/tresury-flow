package com.treasuryflow.repository;

import com.treasuryflow.entity.RiskCheckResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface RiskCheckResultRepository extends JpaRepository<RiskCheckResult, Long> {

    List<RiskCheckResult> findByPaymentIdOrderByIdAsc(Long paymentId);

    /** Of the given payments, those with at least one failed check: one query for a whole page. */
    @Query("select distinct r.payment.id from RiskCheckResult r where r.payment.id in :paymentIds and r.passed = false")
    List<Long> findFlaggedPaymentIds(@Param("paymentIds") Collection<Long> paymentIds);
}
