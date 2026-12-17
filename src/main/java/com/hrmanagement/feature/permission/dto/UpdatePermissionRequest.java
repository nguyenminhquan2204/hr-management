package com.hrmanagement.feature.permission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdatePermissionRequest(
        @NotNull(message = "{validation.id.required}") Long id,
        @NotBlank(message = "{validation.permission.name.required}") String name,
        @NotBlank(message = "{validation.permission.apiPath.required}") String apiPath,
        @NotBlank(message = "{validation.permission.method.required}") String method,
        @NotBlank(message = "{validation.permission.module.required}") String module
) {
}
