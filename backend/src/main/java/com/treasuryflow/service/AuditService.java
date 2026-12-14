package com.treasuryflow.service;

import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.dto.request.AuditLogFilter;
import com.treasuryflow.dto.response.AuditLogResponse;
import com.treasuryflow.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface AuditService {

    /** Records the event in the caller's transaction, so it is kept only if the action is. */
    void record(AuditEvent event);

    PageResponse<AuditLogResponse> search(AuditLogFilter filter, Pageable pageable);
}
