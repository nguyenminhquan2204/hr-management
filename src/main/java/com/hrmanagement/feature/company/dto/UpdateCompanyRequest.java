package com.hrmanagement.feature.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateCompanyRequest(
        @NotNull(message = "{validation.id.required}") Long id,
        @NotBlank(message = "{validation.company.name.required}") String name,
        String description,
        String address,
        String logo
) {
}
