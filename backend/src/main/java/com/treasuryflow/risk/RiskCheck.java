package com.treasuryflow.risk;

import com.treasuryflow.enums.RiskAction;

/** One rule's result together with the action configured for it when it ran. */
public record RiskCheck(String ruleCode, RiskAction action, boolean passed, String message) {

    public boolean blocks() {
        return !passed && action == RiskAction.BLOCK;
    }

    public boolean flags() {
        return !passed && action == RiskAction.FLAG;
    }
}
