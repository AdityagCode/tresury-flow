package com.treasuryflow.repository;

import com.treasuryflow.entity.RiskCheckResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RiskCheckResultRepository extends JpaRepository<RiskCheckResult, Long> {

    List<RiskCheckResult> findByPaymentIdOrderByIdAsc(Long paymentId);
}
