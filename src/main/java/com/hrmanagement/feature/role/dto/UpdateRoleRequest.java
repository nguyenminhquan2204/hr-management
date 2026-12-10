package com.hrmanagement.feature.role.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record UpdateRoleRequest(
        @NotNull(message = "ID must not be null") Long id,
        @NotBlank(message = "Role name must not be blank") String name,
        String description,
        @NotNull(message = "Permission ID list must not be null") List<Long> permissionIds
) {
}
