package com.treasuryflow.dto.request;

import com.treasuryflow.enums.TransactionStatus;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Optional filters for bank transactions. Dates are inclusive business dates. */
public record TransactionFilter(
        Long accountId,
        TransactionStatus status,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
}
