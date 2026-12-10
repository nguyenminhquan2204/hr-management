package com.hrmanagement.feature.company.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateCompanyRequest(
        @NotBlank(message = "Company name must not be blank") String name,
        String description,
        String address,
        String logo
) {
}
