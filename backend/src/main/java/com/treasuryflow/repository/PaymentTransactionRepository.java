package com.treasuryflow.repository;

import com.treasuryflow.entity.PaymentTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    List<PaymentTransaction> findByPaymentIdOrderByProcessedAtAsc(Long paymentId);

    Page<PaymentTransaction> findByAccountId(Long accountId, Pageable pageable);
}
