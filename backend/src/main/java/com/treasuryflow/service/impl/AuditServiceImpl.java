package com.treasuryflow.service.impl;

import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.entity.AuditLog;
import com.treasuryflow.repository.AuditLogRepository;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.util.ClientIp;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;

    @Override
    @Transactional
    public void record(AuditEvent event) {
        auditLogRepository.save(AuditLog.of(
                event.userId(),
                event.action().name(),
                event.entityType(),
                event.entityId(),
                event.details(),
                event.ipAddress() != null ? event.ipAddress() : currentRequestIp()));
    }

    /** The caller's IP when running inside an HTTP request; null for background work. */
    private static String currentRequestIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return ClientIp.of(attributes.getRequest());
        }
        return null;
    }
}
