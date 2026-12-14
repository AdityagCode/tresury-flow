package com.treasuryflow.controller;

import com.treasuryflow.dto.request.TransactionFilter;
import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.dto.response.TransactionResponse;
import com.treasuryflow.service.TransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'FINANCE_MANAGER')")
public class TransactionController {

    private final TransactionService transactionService;

    /** Filters: {@code accountId}, {@code status}, {@code from}, {@code to} (yyyy-MM-dd, inclusive). */
    @GetMapping
    public PageResponse<TransactionResponse> search(
            TransactionFilter filter,
            @PageableDefault(size = 20, sort = "processedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return transactionService.search(filter, pageable);
    }
}
