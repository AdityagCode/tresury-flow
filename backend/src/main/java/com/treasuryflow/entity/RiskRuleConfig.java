package com.treasuryflow.entity;

import com.treasuryflow.enums.RiskAction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Admin-editable settings for one risk rule: whether it runs, whether a failure
 * blocks or only flags the payment, and its parameters (for example a time window).
 * The rule logic itself lives in the {@code risk} package.
 */
@Entity
@Table(name = "risk_rules")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RiskRuleConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Setter
    @Column(length = 255)
    private String description;

    @Setter
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    private Map<String, Object> params = new HashMap<>();

    @Setter
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private RiskAction action;

    @Setter
    @Column(nullable = false)
    private boolean enabled = true;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Map<String, Object> getParams() {
        return params == null ? Map.of() : Map.copyOf(params);
    }
}
