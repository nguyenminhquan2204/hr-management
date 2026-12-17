package com.hrmanagement.feature.company.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateCompanyRequest(
        @NotBlank(message = "{validation.company.name.required}") String name,
        String description,
        String address,
        String logo
) {
}
