package com.treasuryflow.entity;

import com.treasuryflow.exception.InsufficientFundsException;
import com.treasuryflow.support.TestData;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BankAccountTest {

    private final BankAccount account = TestData.account(1L); // balance 25,00,000.00

    @Test
    void reservingLowersTheAvailableBalanceButNotTheBalance() {
        account.reserve(amount("200000.00"));

        assertThat(account.getBalance()).isEqualByComparingTo("2500000.00");
        assertThat(account.getReservedAmount()).isEqualByComparingTo("200000.00");
        assertThat(account.getAvailableBalance()).isEqualByComparingTo("2300000.00");
    }

    @Test
    void theWholeAvailableBalanceCanBeReserved() {
        account.reserve(amount("2500000.00"));

        assertThat(account.getAvailableBalance()).isZero();
    }

    @Test
    void reservingMoreThanIsAvailableIsRefusedAndChangesNothing() {
        account.reserve(amount("2000000.00"));

        assertThatThrownBy(() -> account.reserve(amount("500000.01")))
                .isInstanceOf(InsufficientFundsException.class);
        assertThat(account.getReservedAmount()).isEqualByComparingTo("2000000.00");
    }

    @Test
    void debitTakesTheReservedAmountOutOfTheBalance() {
        account.reserve(amount("200000.00"));

        BigDecimal balanceAfter = account.debitReserved(amount("200000.00"));

        assertThat(balanceAfter).isEqualByComparingTo("2300000.00");
        assertThat(account.getBalance()).isEqualByComparingTo("2300000.00");
        assertThat(account.getReservedAmount()).isZero();
    }

    @Test
    void releaseGivesTheReservationBack() {
        account.reserve(amount("200000.00"));

        account.releaseReservation(amount("200000.00"));

        assertThat(account.getBalance()).isEqualByComparingTo("2500000.00");
        assertThat(account.getAvailableBalance()).isEqualByComparingTo("2500000.00");
    }

    @Test
    void cannotSettleMoreThanIsReserved() {
        account.reserve(amount("100.00"));

        assertThatThrownBy(() -> account.debitReserved(amount("100.01"))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> account.releaseReservation(amount("100.01"))).isInstanceOf(IllegalStateException.class);
        assertThat(account.getBalance()).isEqualByComparingTo("2500000.00");
        assertThat(account.getReservedAmount()).isEqualByComparingTo("100.00");
    }

    @Test
    void amountsMustBePositive() {
        assertThatThrownBy(() -> account.reserve(BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> account.reserve(amount("-1"))).isInstanceOf(IllegalArgumentException.class);
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }
}
