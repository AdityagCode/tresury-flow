package com.treasuryflow.service;

import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.dto.response.UserResponse;
import com.treasuryflow.enums.Role;
import org.springframework.data.domain.Pageable;

public interface UserService {

    /** Lists users, optionally only those with {@code role}. */
    PageResponse<UserResponse> listUsers(Role role, Pageable pageable);
}
