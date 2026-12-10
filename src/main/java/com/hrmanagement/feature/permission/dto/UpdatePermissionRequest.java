package com.hrmanagement.feature.permission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdatePermissionRequest(
        @NotNull(message = "ID must not be null") Long id,
        @NotBlank(message = "Permission name must not be blank") String name,
        @NotBlank(message = "API path must not be blank") String apiPath,
        @NotBlank(message = "HTTP method must not be blank") String method,
        @NotBlank(message = "Module must not be blank") String module
) {
}
