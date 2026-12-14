package com.treasuryflow.mapper;

import com.treasuryflow.dto.response.AuditLogResponse;
import com.treasuryflow.dto.response.NamedRef;
import com.treasuryflow.entity.AuditLog;
import org.springframework.stereotype.Component;

import java.util.Map;

import static com.treasuryflow.util.TimeConversions.toInstant;

@Component
public class AuditLogMapper {

    /** @param userNames names of the users on the page, by id */
    public AuditLogResponse toResponse(AuditLog log, Map<Long, String> userNames) {
        NamedRef user = log.getUserId() == null
                ? null
                : new NamedRef(log.getUserId(), userNames.get(log.getUserId()));
        return new AuditLogResponse(
                log.getId(),
                log.getAction(),
                user,
                log.getEntityType(),
                log.getEntityId(),
                log.getDetails(),
                log.getIpAddress(),
                toInstant(log.getCreatedAt()));
    }
}
