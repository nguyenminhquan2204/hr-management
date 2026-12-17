package com.hrmanagement.feature.role.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record UpdateRoleRequest(
        @NotNull(message = "{validation.id.required}") Long id,
        @NotBlank(message = "{validation.role.name.required}") String name,
        String description,
        @NotNull(message = "{validation.role.permissionIds.required}") List<Long> permissionIds
) {
}
