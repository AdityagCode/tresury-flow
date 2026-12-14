package com.treasuryflow.entity;

import com.treasuryflow.enums.PaymentStatus;
import com.treasuryflow.exception.InvalidStatusTransitionException;
import com.treasuryflow.util.ReferenceNumbers;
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
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A request to pay a vendor from a company account.
 * The status has no setter: it changes only through {@link #transitionTo(PaymentStatus)},
 * which refuses any move the lifecycle in {@link PaymentStatus} does not allow.
 */
@Entity
@Table(name = "payment_requests")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reference_no", nullable = false, unique = true, length = 30)
    private String referenceNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendor_id", nullable = false)
    private Vendor vendor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_account_id", nullable = false)
    private BankAccount sourceAccount;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 255)
    private String purpose;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false, updatable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private User approvedBy;

    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 64)
    private String idempotencyKey;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    /**
     * A new request in {@code PENDING_REVIEW}. It gets a placeholder reference until it has an id;
     * call {@link #assignReferenceNo(String)} right after saving it.
     */
    public static PaymentRequest create(Vendor vendor, BankAccount sourceAccount, BigDecimal amount,
                                        String purpose, User createdBy, String idempotencyKey) {
        PaymentRequest payment = new PaymentRequest();
        payment.referenceNo = ReferenceNumbers.placeholder();
        payment.vendor = vendor;
        payment.sourceAccount = sourceAccount;
        payment.amount = amount;
        payment.purpose = purpose;
        payment.createdBy = createdBy;
        payment.idempotencyKey = idempotencyKey;
        payment.status = PaymentStatus.PENDING_REVIEW;
        return payment;
    }

    /**
     * Moves the payment to {@code target}.
     *
     * @return the status the payment had before the move
     * @throws InvalidStatusTransitionException if the lifecycle does not allow the move
     */
    public PaymentStatus transitionTo(PaymentStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(status, target);
        }
        PaymentStatus previous = status;
        status = target;
        return previous;
    }

    /** Replaces the placeholder reference once. A real reference never changes. */
    public void assignReferenceNo(String finalReferenceNo) {
        if (!ReferenceNumbers.isPlaceholder(referenceNo)) {
            throw new IllegalStateException("Payment " + id + " already has reference " + referenceNo);
        }
        referenceNo = finalReferenceNo;
    }

    public void recordReviewer(User reviewer) {
        reviewedBy = reviewer;
    }

    public void recordApprover(User approver) {
        approvedBy = approver;
    }

    public void recordRejectionReason(String reason) {
        rejectionReason = reason;
    }

    /** True when the request has the same details, for comparing a retried create. */
    public boolean hasSameDetails(Long vendorId, Long sourceAccountId, BigDecimal otherAmount, String otherPurpose) {
        return vendor.getId().equals(vendorId)
                && sourceAccount.getId().equals(sourceAccountId)
                && amount.compareTo(otherAmount) == 0
                && purpose.equals(otherPurpose);
    }

    public boolean isCreatedBy(Long userId) {
        return createdBy.getId().equals(userId);
    }

    public boolean isReviewedBy(Long userId) {
        return reviewedBy != null && reviewedBy.getId().equals(userId);
    }
}
