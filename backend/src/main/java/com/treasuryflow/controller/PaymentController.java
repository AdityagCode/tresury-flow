package com.treasuryflow.controller;

import com.treasuryflow.dto.PaymentCreationResult;
import com.treasuryflow.dto.request.ApprovePaymentRequest;
import com.treasuryflow.dto.request.CreatePaymentRequest;
import com.treasuryflow.dto.request.PaymentFilter;
import com.treasuryflow.dto.request.RejectPaymentRequest;
import com.treasuryflow.dto.request.ReviewPaymentRequest;
import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.dto.response.PaymentDetailResponse;
import com.treasuryflow.dto.response.PaymentSummaryResponse;
import com.treasuryflow.security.AuthenticatedUser;
import com.treasuryflow.service.ApprovalService;
import com.treasuryflow.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * Payment requests. The role checks here are the first layer; the services enforce the
 * rules that depend on the data (ownership, status, segregation of duties, approval limit).
 */
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final PaymentService paymentService;
    private final ApprovalService approvalService;

    /** 201 for a new payment; 200 with the existing payment when the Idempotency-Key was seen before. */
    @PostMapping
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<PaymentDetailResponse> create(@Valid @RequestBody CreatePaymentRequest request,
                                                        @RequestHeader(IDEMPOTENCY_KEY_HEADER) String idempotencyKey,
                                                        @AuthenticationPrincipal AuthenticatedUser user) {
        PaymentCreationResult result = paymentService.create(request, idempotencyKey, user);
        if (!result.created()) {
            return ResponseEntity.ok(result.payment());
        }
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(result.payment().id()).toUri();
        return ResponseEntity.created(location).body(result.payment());
    }

    /** Filters: {@code status}, {@code vendorId}, {@code from} and {@code to} (yyyy-MM-dd, inclusive). */
    @GetMapping
    public PageResponse<PaymentSummaryResponse> list(
            PaymentFilter filter,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return paymentService.list(filter, pageable, user);
    }

    @GetMapping("/{id}")
    public PaymentDetailResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return paymentService.get(id, user);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public PaymentDetailResponse cancel(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return paymentService.cancel(id, user);
    }

    @PostMapping("/{id}/review")
    @PreAuthorize("hasRole('FINANCE_MANAGER')")
    public PaymentDetailResponse review(@PathVariable Long id,
                                        @Valid @RequestBody ReviewPaymentRequest request,
                                        @AuthenticationPrincipal AuthenticatedUser user) {
        return paymentService.review(id, request, user);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('APPROVER')")
    public PaymentDetailResponse approve(@PathVariable Long id,
                                         @Valid @RequestBody(required = false) ApprovePaymentRequest request,
                                         @AuthenticationPrincipal AuthenticatedUser user) {
        ApprovePaymentRequest body = request != null ? request : ApprovePaymentRequest.empty();
        return approvalService.approve(id, body, user);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('APPROVER')")
    public PaymentDetailResponse reject(@PathVariable Long id,
                                        @Valid @RequestBody RejectPaymentRequest request,
                                        @AuthenticationPrincipal AuthenticatedUser user) {
        return approvalService.reject(id, request, user);
    }
}
