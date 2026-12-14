package com.treasuryflow.enums;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static com.treasuryflow.enums.PaymentStatus.APPROVED;
import static com.treasuryflow.enums.PaymentStatus.CANCELLED;
import static com.treasuryflow.enums.PaymentStatus.COMPLETED;
import static com.treasuryflow.enums.PaymentStatus.FAILED;
import static com.treasuryflow.enums.PaymentStatus.PENDING_APPROVAL;
import static com.treasuryflow.enums.PaymentStatus.PENDING_REVIEW;
import static com.treasuryflow.enums.PaymentStatus.PROCESSING;
import static com.treasuryflow.enums.PaymentStatus.REJECTED;
import static org.assertj.core.api.Assertions.assertThat;

class PaymentStatusTest {

    /** The lifecycle from the design, written out independently of the implementation. */
    private static final Map<PaymentStatus, Set<PaymentStatus>> EXPECTED_TRANSITIONS = expectedTransitions();

    private static Map<PaymentStatus, Set<PaymentStatus>> expectedTransitions() {
        Map<PaymentStatus, Set<PaymentStatus>> transitions = new EnumMap<>(PaymentStatus.class);
        transitions.put(PENDING_REVIEW, EnumSet.of(PENDING_APPROVAL, REJECTED, CANCELLED));
        transitions.put(PENDING_APPROVAL, EnumSet.of(APPROVED, REJECTED));
        transitions.put(APPROVED, EnumSet.of(PROCESSING));
        transitions.put(PROCESSING, EnumSet.of(COMPLETED, FAILED));
        transitions.put(COMPLETED, EnumSet.noneOf(PaymentStatus.class));
        transitions.put(FAILED, EnumSet.noneOf(PaymentStatus.class));
        transitions.put(REJECTED, EnumSet.noneOf(PaymentStatus.class));
        transitions.put(CANCELLED, EnumSet.noneOf(PaymentStatus.class));
        return transitions;
    }

    static Stream<Arguments> everyStatusPair() {
        return Arrays.stream(PaymentStatus.values())
                .flatMap(from -> Arrays.stream(PaymentStatus.values()).map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("everyStatusPair")
    void allowsExactlyTheDesignedTransitions(PaymentStatus from, PaymentStatus to) {
        boolean expected = EXPECTED_TRANSITIONS.get(from).contains(to);

        assertThat(from.canTransitionTo(to)).isEqualTo(expected);
    }

    @Test
    void everyStatusHasExpectedTransitionsDefined() {
        assertThat(EXPECTED_TRANSITIONS).containsOnlyKeys(PaymentStatus.values());
    }

    @Test
    void noStatusCanTransitionToNull() {
        for (PaymentStatus status : PaymentStatus.values()) {
            assertThat(status.canTransitionTo(null)).isFalse();
        }
    }

    @Test
    void onlyEndStatesAreTerminal() {
        Set<PaymentStatus> terminal = EnumSet.noneOf(PaymentStatus.class);
        for (PaymentStatus status : PaymentStatus.values()) {
            if (status.isTerminal()) {
                terminal.add(status);
            }
        }

        assertThat(terminal).containsExactlyInAnyOrder(COMPLETED, FAILED, REJECTED, CANCELLED);
    }

    @Test
    void noStatusCanTransitionToItself() {
        for (PaymentStatus status : PaymentStatus.values()) {
            assertThat(status.canTransitionTo(status)).isFalse();
        }
    }
}
