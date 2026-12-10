package com.hrmanagement.feature.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.hrmanagement.util.constant.GenderEnum;

import java.util.List;

public record CreateUserRequest(
        @NotBlank(message = "Name must not be blank") @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters") String name,

        @NotBlank(message = "Email must not be blank") @Email(message = "Email format is invalid") String email,

        @NotBlank(message = "Password must not be blank") @Size(min = 6, message = "Password must be at least 6 characters") String password,

        @Min(value = 1, message = "Age must be greater than 0") @Max(value = 150, message = "Age is invalid") Integer age,

        @Size(max = 255, message = "Address must not exceed 255 characters") String address,

        GenderEnum gender,

        String avatar,

        Long companyId,

        List<Long> roleIds) {
}
