package com.treasuryflow.service.impl;

import com.treasuryflow.config.BusinessProperties;
import com.treasuryflow.dto.request.AuditLogFilter;
import com.treasuryflow.dto.response.AuditLogResponse;
import com.treasuryflow.dto.response.NamedRef;
import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.entity.AuditLog;
import com.treasuryflow.enums.Role;
import com.treasuryflow.mapper.AuditLogMapper;
import com.treasuryflow.repository.AuditLogRepository;
import com.treasuryflow.repository.UserRepository;
import com.treasuryflow.support.TestData;
import com.treasuryflow.util.BusinessCalendar;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditServiceImplTest {

    private static final Pageable PAGE = PageRequest.of(0, 50);
    private static final AuditLogFilter NO_FILTER = new AuditLogFilter(null, null, null, null, null, null);

    @Mock
    private AuditLogRepository auditLogRepository;
    @Mock
    private UserRepository userRepository;

    private AuditServiceImpl auditService;

    @BeforeEach
    void setUp() {
        auditService = new AuditServiceImpl(auditLogRepository, userRepository, new AuditLogMapper(),
                new BusinessCalendar(new BusinessProperties(ZoneId.of("Asia/Kolkata")), Clock.systemUTC()));
    }

    @Test
    void namesTheUsersOnThePageWithOneLookup() {
        givenLogs(AuditLog.of(2L, "PAYMENT_CREATED", "PAYMENT", 7L, Map.of(), "127.0.0.1"),
                AuditLog.of(2L, "LOGIN_SUCCESS", "USER", 2L, null, "127.0.0.1"),
                AuditLog.of(null, "PAYMENT_COMPLETED", "PAYMENT", 7L, Map.of("bankRef", "SIMBANK1"), null));
        when(userRepository.findAllById(Set.of(2L)))
                .thenReturn(List.of(TestData.user(2L, Role.EMPLOYEE, "hash")));

        PageResponse<AuditLogResponse> result = auditService.search(NO_FILTER, PAGE);

        assertThat(result.content()).extracting(AuditLogResponse::user)
                .containsExactly(new NamedRef(2L, "User 2"), new NamedRef(2L, "User 2"), null);
        assertThat(result.content().get(2).details()).containsEntry("bankRef", "SIMBANK1");
    }

    @Test
    void pageOfSystemEntriesNeedsNoUserLookup() {
        givenLogs(AuditLog.of(null, "PAYMENT_FAILED", "PAYMENT", 8L, Map.of(), null));

        auditService.search(NO_FILTER, PAGE);

        verify(userRepository, never()).findAllById(anyIterable());
    }

    @Test
    void fromAfterToIsRefused() {
        AuditLogFilter backwards = new AuditLogFilter(null, null, null, null,
                LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 1));

        assertThatThrownBy(() -> auditService.search(backwards, PAGE))
                .hasMessage("'from' must not be after 'to'");
    }

    @SuppressWarnings("unchecked")
    private void givenLogs(AuditLog... logs) {
        when(auditLogRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(logs), PAGE, logs.length));
    }
}
