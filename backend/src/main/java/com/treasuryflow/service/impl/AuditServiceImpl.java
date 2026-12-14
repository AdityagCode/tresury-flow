package com.treasuryflow.service.impl;

import com.treasuryflow.dto.AuditEvent;
import com.treasuryflow.dto.request.AuditLogFilter;
import com.treasuryflow.dto.response.AuditLogResponse;
import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.entity.AuditLog;
import com.treasuryflow.entity.User;
import com.treasuryflow.mapper.AuditLogMapper;
import com.treasuryflow.repository.AuditLogRepository;
import com.treasuryflow.repository.UserRepository;
import com.treasuryflow.repository.specification.AuditLogSpecifications;
import com.treasuryflow.service.AuditService;
import com.treasuryflow.util.BusinessCalendar;
import com.treasuryflow.util.ClientIp;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final AuditLogMapper auditLogMapper;
    private final BusinessCalendar calendar;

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

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(AuditLogFilter filter, Pageable pageable) {
        Page<AuditLog> page = auditLogRepository.findAll(
                AuditLogSpecifications.matching(filter, calendar.between(filter.from(), filter.to())), pageable);
        Map<Long, String> userNames = namesOfUsersIn(page);
        return PageResponse.from(page, log -> auditLogMapper.toResponse(log, userNames));
    }

    /** One query for the names of everyone on the page. */
    private Map<Long, String> namesOfUsersIn(Page<AuditLog> page) {
        Set<Long> userIds = page.getContent().stream()
                .map(AuditLog::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));
    }

    /** The caller's IP when running inside an HTTP request; null for background work. */
    private static String currentRequestIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return ClientIp.of(attributes.getRequest());
        }
        return null;
    }
}
