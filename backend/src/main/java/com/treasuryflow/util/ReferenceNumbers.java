package com.treasuryflow.util;

import java.util.UUID;

/** Human-readable reference numbers, such as PAY-2026-000123. */
public final class ReferenceNumbers {

    private static final String PAYMENT_FORMAT = "PAY-%d-%06d";
    private static final String PLACEHOLDER_PREFIX = "TMP-";
    private static final int PLACEHOLDER_RANDOM_LENGTH = 26;

    private ReferenceNumbers() {
    }

    public static String payment(int year, long paymentId) {
        return PAYMENT_FORMAT.formatted(year, paymentId);
    }

    /**
     * A unique stand-in used for the moment between inserting a payment and knowing its id.
     * It is replaced in the same transaction, so it is never committed.
     */
    public static String placeholder() {
        String random = UUID.randomUUID().toString().replace("-", "");
        return PLACEHOLDER_PREFIX + random.substring(0, PLACEHOLDER_RANDOM_LENGTH);
    }

    public static boolean isPlaceholder(String referenceNo) {
        return referenceNo != null && referenceNo.startsWith(PLACEHOLDER_PREFIX);
    }
}
