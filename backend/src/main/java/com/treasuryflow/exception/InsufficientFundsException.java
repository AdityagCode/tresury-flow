package com.treasuryflow.exception;

import org.springframework.http.HttpStatus;

import java.math.BigDecimal;

import static com.treasuryflow.util.Money.format;

/** The account cannot cover a payment right now. */
public class InsufficientFundsException extends BusinessException {

    public InsufficientFundsException(String accountName, BigDecimal available, BigDecimal requested) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Available balance %s in %s is less than %s"
                .formatted(format(available), accountName, format(requested)));
    }
}
