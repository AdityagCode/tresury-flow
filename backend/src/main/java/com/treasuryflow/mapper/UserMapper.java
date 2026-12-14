package com.treasuryflow.mapper;

import com.treasuryflow.dto.response.UserResponse;
import com.treasuryflow.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getApprovalLimit(),
                user.isActive());
    }
}
