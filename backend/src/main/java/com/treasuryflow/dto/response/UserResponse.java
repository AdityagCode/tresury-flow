package com.treasuryflow.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.treasuryflow.enums.Role;

import java.math.BigDecimal;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        Role role,
        @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal approvalLimit,
        boolean active) {
}
