package com.treasuryflow.risk;

/** What one rule concluded. The message explains a failure in words a reviewer understands. */
public record RiskOutcome(boolean passed, String message) {

    public static RiskOutcome pass(String message) {
        return new RiskOutcome(true, message);
    }

    public static RiskOutcome fail(String message) {
        return new RiskOutcome(false, message);
    }
}
