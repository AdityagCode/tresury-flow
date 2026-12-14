package com.treasuryflow.support;

import com.treasuryflow.config.SecurityProperties;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.RiskRuleConfig;
import com.treasuryflow.entity.User;
import com.treasuryflow.entity.Vendor;
import com.treasuryflow.enums.RiskAction;
import com.treasuryflow.enums.Role;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Shared builders for unit tests. */
public final class TestData {

    public static final String JWT_SECRET = "unit-test-secret-that-is-comfortably-longer-than-32-bytes";
    public static final int MAX_FAILED_ATTEMPTS = 3;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    public static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(15);
    public static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(7);

    private TestData() {
    }

    public static SecurityProperties securityProperties() {
        return securityProperties(JWT_SECRET);
    }

    public static SecurityProperties securityProperties(String jwtSecret) {
        return new SecurityProperties(
                new SecurityProperties.Jwt(jwtSecret, "treasuryflow", ACCESS_TOKEN_TTL, REFRESH_TOKEN_TTL),
                new SecurityProperties.Login(MAX_FAILED_ATTEMPTS, LOCK_DURATION),
                new SecurityProperties.RefreshCookie(false),
                new SecurityProperties.Cors(List.of("http://localhost:5173")));
    }

    /** A user with an id, as if loaded from the database. Approvers get a ₹1,00,000 limit. */
    public static User user(long id, Role role, String passwordHash) {
        BigDecimal limit = role == Role.APPROVER ? new BigDecimal("100000.00") : null;
        return user(id, role, passwordHash, limit);
    }

    public static User user(long id, Role role, String passwordHash, BigDecimal approvalLimit) {
        User user = User.create("User " + id, "user" + id + "@treasuryflow.test", passwordHash, role, approvalLimit);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    public static Vendor vendor(long id) {
        Vendor vendor = Vendor.create("Vendor " + id, "9120100" + id, "UTIB0000123");
        ReflectionTestUtils.setField(vendor, "id", id);
        return vendor;
    }

    public static BankAccount account(long id) {
        BankAccount account = BankAccount.open("Account " + id, "HDFC Bank", "5010001234" + id, "INR",
                new BigDecimal("2500000.00"), new BigDecimal("1000000.00"));
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    /** A risk rule configuration row, as if loaded from the database. */
    public static RiskRuleConfig riskRule(long id, String code, RiskAction action, boolean enabled,
                                          Map<String, Object> params) {
        RiskRuleConfig rule = BeanUtils.instantiateClass(RiskRuleConfig.class);
        ReflectionTestUtils.setField(rule, "id", id);
        ReflectionTestUtils.setField(rule, "code", code);
        rule.setAction(action);
        rule.setEnabled(enabled);
        rule.setParams(new HashMap<>(params));
        return rule;
    }

    /** A saved payment in PENDING_REVIEW, as if loaded from the database. */
    public static PaymentRequest payment(long id, User createdBy, String amount) {
        PaymentRequest payment = PaymentRequest.create(vendor(4L), account(1L), new BigDecimal(amount),
                "Software subscription", createdBy, "idem-key-" + id);
        ReflectionTestUtils.setField(payment, "id", id);
        return payment;
    }
}
