package com.treasuryflow.entity;

import com.treasuryflow.enums.RiskAction;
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

import java.time.LocalDateTime;

/** The outcome of one risk rule for one payment, kept so the reviewer can see it. */
@Entity
@Table(name = "risk_check_results")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RiskCheckResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false)
    private PaymentRequest payment;

    @Column(name = "rule_code", nullable = false, length = 40, updatable = false)
    private String ruleCode;

    /** The rule's action when it ran, kept even if an admin changes the rule later. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10, updatable = false)
    private RiskAction action;

    @Column(nullable = false, updatable = false)
    private boolean passed;

    @Column(length = 255, updatable = false)
    private String message;

    @CreationTimestamp
    @Column(name = "checked_at", nullable = false, updatable = false)
    private LocalDateTime checkedAt;

    public static RiskCheckResult of(PaymentRequest payment, String ruleCode, RiskAction action,
                                     boolean passed, String message) {
        RiskCheckResult result = new RiskCheckResult();
        result.payment = payment;
        result.ruleCode = ruleCode;
        result.action = action;
        result.passed = passed;
        result.message = message;
        return result;
    }
}
