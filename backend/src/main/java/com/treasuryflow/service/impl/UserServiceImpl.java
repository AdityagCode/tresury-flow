package com.treasuryflow.service.impl;

import com.treasuryflow.dto.response.PageResponse;
import com.treasuryflow.dto.response.UserResponse;
import com.treasuryflow.entity.User;
import com.treasuryflow.enums.Role;
import com.treasuryflow.mapper.UserMapper;
import com.treasuryflow.repository.UserRepository;
import com.treasuryflow.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(Role role, Pageable pageable) {
        Page<User> users = role == null
                ? userRepository.findAll(pageable)
                : userRepository.findByRole(role, pageable);
        return PageResponse.from(users, userMapper::toResponse);
    }
}
