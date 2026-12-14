package com.treasuryflow.enums;

/** What happens when a risk rule fails. */
public enum RiskAction {
    /** The payment request is refused at creation. */
    BLOCK,
    /** The payment request is created, and the failure is shown to the reviewer. */
    FLAG
}
