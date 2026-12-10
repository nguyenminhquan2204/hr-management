package com.hrmanagement.feature.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateCompanyRequest(
        @NotNull(message = "ID must not be null") Long id,
        @NotBlank(message = "Company name must not be blank") String name,
        String description,
        String address,
        String logo
) {
}
