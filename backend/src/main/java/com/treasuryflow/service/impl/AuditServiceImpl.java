package com.treasuryflow.service.impl;

import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.entity.AuditLog;
import com.treasuryflow.repository.AuditLogRepository;
import com.treasuryflow.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
                event.ipAddress()));
    }
}
