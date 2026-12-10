package com.hrmanagement.feature.role.dto;

import com.hrmanagement.feature.permission.dto.PermissionResponse;
import com.hrmanagement.feature.role.Role;

import java.time.Instant;
import java.util.List;

public record RoleResponse(
        Long id,
        String name,
        String description,
        List<PermissionResponse> permissions,
        Instant createdAt,
        Instant updatedAt
) {
    public static RoleResponse fromEntity(Role role) {
        List<PermissionResponse> permissionResponses = role.getPermissions().stream()
                .map(PermissionResponse::fromEntity)
                .toList();
        return new RoleResponse(
                role.getId(),
                role.getName(),
                role.getDescription(),
                permissionResponses,
                role.getCreatedAt(),
                role.getUpdatedAt()
        );
    }
}
