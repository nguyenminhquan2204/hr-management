package com.hrmanagement.feature.permission.dto;

import jakarta.validation.constraints.NotBlank;

public record CreatePermissionRequest(
        @NotBlank(message = "{validation.permission.name.required}") String name,
        @NotBlank(message = "{validation.permission.apiPath.required}") String apiPath,
        @NotBlank(message = "{validation.permission.method.required}") String method,
        @NotBlank(message = "{validation.permission.module.required}") String module
) {
}
