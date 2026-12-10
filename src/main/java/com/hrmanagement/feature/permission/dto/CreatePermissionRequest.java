package com.hrmanagement.feature.permission.dto;

import jakarta.validation.constraints.NotBlank;

public record CreatePermissionRequest(
        @NotBlank(message = "Permission name must not be blank") String name,
        @NotBlank(message = "API path must not be blank") String apiPath,
        @NotBlank(message = "HTTP method must not be blank") String method,
        @NotBlank(message = "Module must not be blank") String module
) {
}
