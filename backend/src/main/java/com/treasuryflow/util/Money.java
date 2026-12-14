package com.treasuryflow.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Formats rupee amounts with Indian digit grouping (25,00,000.00) for messages shown to users.
 * Java's NumberFormat cannot do this: it groups every three digits even for the en-IN locale.
 */
public final class Money {

    private static final int DECIMALS = 2;
    private static final int LAST_GROUP = 3;
    private static final int OTHER_GROUPS = 2;

    private Money() {
    }

    public static String format(BigDecimal amount) {
        String plain = amount.setScale(DECIMALS, RoundingMode.HALF_UP).abs().toPlainString();
        int point = plain.indexOf('.');
        String sign = amount.signum() < 0 ? "-" : "";
        return sign + group(plain.substring(0, point)) + plain.substring(point);
    }

    /** 2500000 -> 25,00,000: the last three digits, then pairs. */
    private static String group(String digits) {
        if (digits.length() <= LAST_GROUP) {
            return digits;
        }
        StringBuilder grouped = new StringBuilder(digits.substring(digits.length() - LAST_GROUP));
        int end = digits.length() - LAST_GROUP;
        while (end > 0) {
            int start = Math.max(0, end - OTHER_GROUPS);
            grouped.insert(0, digits.substring(start, end) + ",");
            end = start;
        }
        return grouped.toString();
    }
}
