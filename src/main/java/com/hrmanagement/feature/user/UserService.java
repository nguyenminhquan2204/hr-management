package com.hrmanagement.feature.user;

import org.springframework.data.domain.Pageable;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.user.dto.CreateUserRequest;
import com.hrmanagement.feature.user.dto.UpdateUserRequest;
import com.hrmanagement.feature.user.dto.UserFilterRequest;
import com.hrmanagement.feature.user.dto.UserResponse;

public interface UserService {

    UserResponse create(CreateUserRequest request);

    UserResponse update(UpdateUserRequest request);

    UserResponse getById(Long id);

    ResultPaginationDTO filter(UserFilterRequest filter, Pageable pageable);

    void delete(Long id);
}
