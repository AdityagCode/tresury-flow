package com.treasuryflow.repository;

import com.treasuryflow.entity.PaymentTransaction;
import com.treasuryflow.repository.projection.TransactionTotal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PaymentTransactionRepository
        extends JpaRepository<PaymentTransaction, Long>, JpaSpecificationExecutor<PaymentTransaction> {

    List<PaymentTransaction> findByPaymentIdOrderByProcessedAtAsc(Long paymentId);

    /** Loads the payment, its vendor and the account in the same query, avoiding one query per row. */
    @Override
    @EntityGraph(attributePaths = {"payment", "payment.vendor", "account"})
    Page<PaymentTransaction> findAll(Specification<PaymentTransaction> specification, Pageable pageable);

    /** Dashboard: bank outcomes in a time range. Outcomes with no transactions are absent. */
    @Query("""
            select new com.treasuryflow.repository.projection.TransactionTotal(t.status, count(t), sum(t.amount))
            from PaymentTransaction t
            where t.processedAt >= :from and t.processedAt < :to
            group by t.status
            """)
    List<TransactionTotal> totalsByStatusBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
