package com.treasuryflow.entity;

import com.treasuryflow.exception.InsufficientFundsException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A company bank account that payments are made from.
 * Funds are reserved when a payment is approved and debited when it completes,
 * so the available balance is {@code balance - reservedAmount}.
 */
@Entity
@Table(name = "bank_accounts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BankAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Column(name = "account_name", nullable = false, length = 100)
    private String accountName;

    @Setter
    @Column(name = "bank_name", nullable = false, length = 100)
    private String bankName;

    @Column(name = "account_number", nullable = false, unique = true, length = 30)
    private String accountNumber;

    @Column(nullable = false, columnDefinition = "char(3)")
    private String currency;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal balance;

    @Column(name = "reserved_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal reservedAmount = BigDecimal.ZERO;

    @Setter
    @Column(name = "daily_limit", nullable = false, precision = 15, scale = 2)
    private BigDecimal dailyLimit;

    @Setter
    @Column(nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public static BankAccount open(String accountName, String bankName, String accountNumber,
                                   String currency, BigDecimal openingBalance, BigDecimal dailyLimit) {
        BankAccount account = new BankAccount();
        account.accountName = accountName;
        account.bankName = bankName;
        account.accountNumber = accountNumber;
        account.currency = currency;
        account.balance = openingBalance;
        account.dailyLimit = dailyLimit;
        return account;
    }

    public BigDecimal getAvailableBalance() {
        return balance.subtract(reservedAmount);
    }

    /**
     * Sets {@code amount} aside for an approved payment, so no other payment can spend it.
     *
     * @throws InsufficientFundsException if the available balance is smaller than the amount
     */
    public void reserve(BigDecimal amount) {
        requirePositive(amount);
        if (getAvailableBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(accountName, getAvailableBalance(), amount);
        }
        reservedAmount = reservedAmount.add(amount);
    }

    /** Gives back a reservation, for example when the bank rejects the payment. */
    public void releaseReservation(BigDecimal amount) {
        requireReserved(amount);
        reservedAmount = reservedAmount.subtract(amount);
    }

    /**
     * Takes a reserved amount out of the account once the bank has paid it.
     *
     * @return the balance after the debit
     */
    public BigDecimal debitReserved(BigDecimal amount) {
        requireReserved(amount);
        reservedAmount = reservedAmount.subtract(amount);
        balance = balance.subtract(amount);
        return balance;
    }

    private void requireReserved(BigDecimal amount) {
        requirePositive(amount);
        if (reservedAmount.compareTo(amount) < 0) {
            throw new IllegalStateException("Account %d has only %s reserved, cannot settle %s"
                    .formatted(id, reservedAmount.toPlainString(), amount.toPlainString()));
        }
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
    }
}
