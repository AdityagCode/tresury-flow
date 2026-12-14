package com.treasuryflow.exception;

import com.treasuryflow.enums.PaymentStatus;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class InvalidStatusTransitionException extends BusinessException {

    private final PaymentStatus from;
    private final PaymentStatus to;

    public InvalidStatusTransitionException(PaymentStatus from, PaymentStatus to) {
        super(HttpStatus.CONFLICT, "Payment cannot move from %s to %s".formatted(from, to));
        this.from = from;
        this.to = to;
    }
}
