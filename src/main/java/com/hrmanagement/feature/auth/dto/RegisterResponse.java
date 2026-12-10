package com.hrmanagement.feature.auth.dto;

import com.hrmanagement.feature.user.User;
import com.hrmanagement.util.constant.GenderEnum;

import java.time.Instant;

public record RegisterResponse(
        Long id,
        String name,
        String email,
        Integer age,
        GenderEnum gender,
        String address,
        Instant createdAt
) {
    public static RegisterResponse fromEntity(User user) {
        return new RegisterResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getAge(),
                user.getGender(),
                user.getAddress(),
                user.getCreatedAt()
        );
    }
}
