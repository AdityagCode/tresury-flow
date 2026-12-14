package com.treasuryflow.entity;

import com.treasuryflow.enums.TransactionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** The bank's result for one attempt to execute a payment. */
@Entity
@Table(name = "transactions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false)
    private PaymentRequest payment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private BankAccount account;

    @Column(nullable = false, precision = 15, scale = 2, updatable = false)
    private BigDecimal amount;

    /** Account balance right after the debit. Null when the transaction failed. */
    @Column(name = "balance_after", precision = 15, scale = 2, updatable = false)
    private BigDecimal balanceAfter;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 15, updatable = false)
    private TransactionStatus status;

    @Column(name = "bank_ref", length = 40, updatable = false)
    private String bankRef;

    @Column(name = "failure_reason", length = 255, updatable = false)
    private String failureReason;

    @CreationTimestamp
    @Column(name = "processed_at", nullable = false, updatable = false)
    private LocalDateTime processedAt;

    public static PaymentTransaction success(PaymentRequest payment, BankAccount account,
                                             BigDecimal amount, BigDecimal balanceAfter, String bankRef) {
        PaymentTransaction transaction = base(payment, account, amount, TransactionStatus.SUCCESS);
        transaction.balanceAfter = balanceAfter;
        transaction.bankRef = bankRef;
        return transaction;
    }

    public static PaymentTransaction failure(PaymentRequest payment, BankAccount account,
                                             BigDecimal amount, String bankRef, String failureReason) {
        PaymentTransaction transaction = base(payment, account, amount, TransactionStatus.FAILED);
        transaction.bankRef = bankRef;
        transaction.failureReason = failureReason;
        return transaction;
    }

    private static PaymentTransaction base(PaymentRequest payment, BankAccount account,
                                           BigDecimal amount, TransactionStatus status) {
        PaymentTransaction transaction = new PaymentTransaction();
        transaction.payment = payment;
        transaction.account = account;
        transaction.amount = amount;
        transaction.status = status;
        return transaction;
    }
}
