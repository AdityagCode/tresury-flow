package com.treasuryflow.bank;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;

/**
 * A stand-in for a real bank. It waits a little, as a bank would, and rejects a configurable
 * share of transfers with a realistic reason.
 *
 * <p>Like a real bank it is idempotent by reference: asking again about the same payment returns
 * the first answer. It keeps those answers in memory only, so they are forgotten on restart;
 * a real bank would be asked for the status of the reference instead.
 */
@Slf4j
@Component
public class SimulatedBankGateway implements BankGateway {

    private static final String BANK_REF_PREFIX = "SIMBANK";
    private static final int BANK_REF_DIGITS = 10;
    private static final List<String> FAILURE_REASONS = List.of(
            "Beneficiary account is closed",
            "Beneficiary bank did not respond in time",
            "Beneficiary name does not match the account");

    private final BankSimulatorProperties properties;
    private final RandomGenerator random;
    private final Map<String, BankTransferResult> resultsByReference = new ConcurrentHashMap<>();

    @Autowired
    public SimulatedBankGateway(BankSimulatorProperties properties) {
        this(properties, RandomGenerator.getDefault());
    }

    SimulatedBankGateway(BankSimulatorProperties properties, RandomGenerator random) {
        this.properties = properties;
        this.random = random;
    }

    @Override
    public BankTransferResult transfer(BankTransferRequest request) {
        return resultsByReference.computeIfAbsent(request.reference(), reference -> decide(request));
    }

    private BankTransferResult decide(BankTransferRequest request) {
        pause(randomDelay());
        String bankRef = newBankRef();
        BankTransferResult result = random.nextDouble() < properties.failureRate()
                ? BankTransferResult.rejected(bankRef, FAILURE_REASONS.get(random.nextInt(FAILURE_REASONS.size())))
                : BankTransferResult.accepted(bankRef);
        log.info("Simulated bank {} transfer {} of {} {}: {}", result.accepted() ? "accepted" : "rejected",
                request.reference(), request.amount(), request.currency(), bankRef);
        return result;
    }

    private Duration randomDelay() {
        long min = properties.minDelay().toMillis();
        long max = Math.max(min, properties.maxDelay().toMillis());
        return Duration.ofMillis(min == max ? min : random.nextLong(min, max + 1));
    }

    private String newBankRef() {
        StringBuilder ref = new StringBuilder(BANK_REF_PREFIX);
        for (int i = 0; i < BANK_REF_DIGITS; i++) {
            ref.append(random.nextInt(10));
        }
        return ref.toString();
    }

    private static void pause(Duration delay) {
        if (delay.isZero()) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BankUnavailableException("Interrupted while waiting for the bank", ex);
        }
    }
}
