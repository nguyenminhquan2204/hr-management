package com.hrmanagement.feature.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.hrmanagement.util.constant.GenderEnum;

public record RegisterRequest(
        @NotBlank(message = "{validation.name.required}")
        @Size(min = 2, max = 100, message = "{validation.name.size}")
        String name,

        @NotBlank(message = "{validation.email.required}")
        @Email(message = "{validation.email.invalid}")
        String email,

        @NotBlank(message = "{validation.password.required}")
        @Size(min = 8, max = 100, message = "{validation.password.min}")
        String password,

        @Min(value = 1, message = "{validation.age.min}")
        @Max(value = 150, message = "{validation.age.max}")
        Integer age,

        GenderEnum gender,

        @Size(max = 255, message = "{validation.address.max}")
        String address
) {
}
