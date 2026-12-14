package com.treasuryflow.service;

/** Executes approved payments through the bank. */
public interface PaymentProcessingService {

    /**
     * Sends an APPROVED (or stuck PROCESSING) payment to the bank and settles it: COMPLETED with the
     * account debited, or FAILED with the reservation released. Safe to call more than once for the
     * same payment; a payment in any other status is left alone.
     */
    void process(Long paymentId);
}
