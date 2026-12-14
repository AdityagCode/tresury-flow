package com.treasuryflow.mapper;

import com.treasuryflow.dto.response.BankTransactionResponse;
import com.treasuryflow.dto.response.NamedRef;
import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.dto.response.PaymentSummaryResponse;
import com.treasuryflow.dto.response.RiskCheckResponse;
import com.treasuryflow.dto.response.StatusHistoryResponse;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.PaymentStatusHistory;
import com.treasuryflow.entity.PaymentTransaction;
import com.treasuryflow.entity.RiskCheckResult;
import com.treasuryflow.entity.User;
import com.treasuryflow.entity.Vendor;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.treasuryflow.util.TimeConversions.toInstant;

@Component
public class PaymentMapper {

    public PaymentSummaryResponse toSummary(PaymentRequest payment, boolean flagged) {
        return new PaymentSummaryResponse(
                payment.getId(),
                payment.getReferenceNo(),
                payment.getVendor().getName(),
                payment.getSourceAccount().getAccountName(),
                payment.getAmount(),
                payment.getSourceAccount().getCurrency(),
                payment.getStatus(),
                flagged,
                payment.getCreatedBy().getFullName(),
                toInstant(payment.getCreatedAt()));
    }

    public PaymentDetailResponse toDetail(PaymentRequest payment, List<RiskCheckResult> riskResults,
                                          List<PaymentTransaction> transactions,
                                          List<PaymentStatusHistory> history) {
        return new PaymentDetailResponse(
                payment.getId(),
                payment.getReferenceNo(),
                payment.getStatus(),
                payment.getAmount(),
                payment.getSourceAccount().getCurrency(),
                payment.getPurpose(),
                ref(payment.getVendor()),
                ref(payment.getSourceAccount()),
                ref(payment.getCreatedBy()),
                ref(payment.getReviewedBy()),
                ref(payment.getApprovedBy()),
                payment.getRejectionReason(),
                toInstant(payment.getCreatedAt()),
                toInstant(payment.getUpdatedAt()),
                riskResults.stream().map(this::toRiskCheck).toList(),
                transactions.stream().map(this::toBankTransaction).toList(),
                history.stream().map(this::toHistory).toList());
    }

    private BankTransactionResponse toBankTransaction(PaymentTransaction transaction) {
        return new BankTransactionResponse(transaction.getStatus(), transaction.getBankRef(),
                transaction.getFailureReason(), toInstant(transaction.getProcessedAt()));
    }

    private RiskCheckResponse toRiskCheck(RiskCheckResult result) {
        return new RiskCheckResponse(result.getRuleCode(), result.getAction(), result.isPassed(), result.getMessage());
    }

    private StatusHistoryResponse toHistory(PaymentStatusHistory entry) {
        return new StatusHistoryResponse(
                entry.getFromStatus(),
                entry.getToStatus(),
                ref(entry.getChangedBy()),
                entry.getRemarks(),
                toInstant(entry.getChangedAt()));
    }

    private static NamedRef ref(User user) {
        return user == null ? null : new NamedRef(user.getId(), user.getFullName());
    }

    private static NamedRef ref(Vendor vendor) {
        return new NamedRef(vendor.getId(), vendor.getName());
    }

    private static NamedRef ref(BankAccount account) {
        return new NamedRef(account.getId(), account.getAccountName() + " (" + account.getBankName() + ")");
    }
}
