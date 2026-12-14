package com.treasuryflow.mapper;

import com.treasuryflow.dto.response.NamedRef;
import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.dto.response.PaymentSummaryResponse;
import com.treasuryflow.dto.response.StatusHistoryResponse;
import com.treasuryflow.entity.BankAccount;
import com.treasuryflow.entity.PaymentRequest;
import com.treasuryflow.entity.PaymentStatusHistory;
import com.treasuryflow.entity.User;
import com.treasuryflow.entity.Vendor;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.treasuryflow.util.TimeConversions.toInstant;

@Component
public class PaymentMapper {

    public PaymentSummaryResponse toSummary(PaymentRequest payment) {
        return new PaymentSummaryResponse(
                payment.getId(),
                payment.getReferenceNo(),
                payment.getVendor().getName(),
                payment.getSourceAccount().getAccountName(),
                payment.getAmount(),
                payment.getSourceAccount().getCurrency(),
                payment.getStatus(),
                payment.getCreatedBy().getFullName(),
                toInstant(payment.getCreatedAt()));
    }

    public PaymentDetailResponse toDetail(PaymentRequest payment, List<PaymentStatusHistory> history) {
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
                history.stream().map(this::toHistory).toList());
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
