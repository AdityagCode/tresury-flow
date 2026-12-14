package com.treasuryflow.mapper;

import com.treasuryflow.dto.response.NamedRef;
import com.treasuryflow.dto.response.TransactionResponse;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.PaymentTransaction;
import org.springframework.stereotype.Component;

import static com.treasuryflow.util.TimeConversions.toInstant;

@Component
public class TransactionMapper {

    public TransactionResponse toResponse(PaymentTransaction transaction) {
        PaymentRequest payment = transaction.getPayment();
        BankAccount account = transaction.getAccount();
        return new TransactionResponse(
                transaction.getId(),
                payment.getId(),
                payment.getReferenceNo(),
                payment.getVendor().getName(),
                new NamedRef(account.getId(), account.getAccountName()),
                transaction.getAmount(),
                account.getCurrency(),
                transaction.getStatus(),
                transaction.getBalanceAfter(),
                transaction.getBankRef(),
                transaction.getFailureReason(),
                toInstant(transaction.getProcessedAt()));
    }
}
