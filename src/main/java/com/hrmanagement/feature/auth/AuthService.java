package com.hrmanagement.feature.auth;

import com.hrmanagement.feature.auth.dto.LoginRequest;
import com.hrmanagement.feature.auth.dto.LoginResponse;
import com.hrmanagement.feature.auth.dto.RegisterRequest;
import com.hrmanagement.feature.auth.dto.RegisterResponse;
import com.hrmanagement.feature.user.dto.UserResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request, String deviceInfo, String ipAddress);

    RegisterResponse register(RegisterRequest request);

    LoginResponse refresh(String rawRefreshToken);

    void logout(String rawRefreshToken);

    UserResponse getMe(String email);
}
