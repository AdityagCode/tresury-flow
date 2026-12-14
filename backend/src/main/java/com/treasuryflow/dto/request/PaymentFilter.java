package com.treasuryflow.dto.request;

import com.treasuryflow.enums.PaymentStatus;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Optional filters for listing payments, bound from query parameters. Dates are inclusive. */
public record PaymentFilter(
        PaymentStatus status,
        Long vendorId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
}
