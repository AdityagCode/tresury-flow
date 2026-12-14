package com.treasuryflow.bank;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class SimulatedBankGatewayTest {

    private static final BankTransferRequest REQUEST = new BankTransferRequest(
            "PAY-2026-000001", new BigDecimal("200000.00"), "INR", "50100012341", "918020012345", "UTIB0000123");

    @Test
    void acceptsWhenTheFailureRateIsZero() {
        BankTransferResult result = gateway(0.0).transfer(REQUEST);

        assertThat(result.accepted()).isTrue();
        assertThat(result.bankRef()).matches("SIMBANK\\d{10}");
        assertThat(result.failureReason()).isNull();
    }

    @Test
    void rejectsWithAReasonWhenTheFailureRateIsOne() {
        BankTransferResult result = gateway(1.0).transfer(REQUEST);

        assertThat(result.accepted()).isFalse();
        assertThat(result.bankRef()).startsWith("SIMBANK");
        assertThat(result.failureReason()).isNotBlank();
    }

    @Test
    void sameReferenceGetsTheSameAnswer() {
        SimulatedBankGateway gateway = gateway(0.5);

        BankTransferResult first = gateway.transfer(REQUEST);

        for (int i = 0; i < 20; i++) {
            assertThat(gateway.transfer(REQUEST)).isEqualTo(first);
        }
    }

    @Test
    void rejectsRoughlyTheConfiguredShare() {
        SimulatedBankGateway gateway = gateway(0.1);
        int rejected = 0;
        for (int i = 0; i < 1_000; i++) {
            BankTransferRequest request = new BankTransferRequest("PAY-" + i, BigDecimal.TEN, "INR", "1", "2", "3");
            if (!gateway.transfer(request).accepted()) {
                rejected++;
            }
        }
        assertThat(rejected).isBetween(60, 140);
    }

    private static SimulatedBankGateway gateway(double failureRate) {
        return new SimulatedBankGateway(
                new BankSimulatorProperties(failureRate, Duration.ZERO, Duration.ZERO), new Random(42));
    }
}
