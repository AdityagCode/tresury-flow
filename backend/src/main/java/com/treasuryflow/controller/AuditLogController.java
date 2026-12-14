package com.treasuryflow.controller;

import com.treasuryflow.dto.request.AuditLogFilter;
import com.treasuryflow.dto.response.AuditLogResponse;
import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'FINANCE_MANAGER')")
public class AuditLogController {

    private final AuditService auditService;

    /** Filters: {@code userId}, {@code action}, {@code entityType}, {@code entityId}, {@code from}, {@code to}. */
    @GetMapping
    public PageResponse<AuditLogResponse> search(
            AuditLogFilter filter,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return auditService.search(filter, pageable);
    }
}
