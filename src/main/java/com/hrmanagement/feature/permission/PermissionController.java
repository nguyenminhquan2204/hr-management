package com.hrmanagement.feature.permission;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hrmanagement.config.i18n.Messages;
import com.hrmanagement.dto.ApiResponse;
import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.permission.dto.CreatePermissionRequest;
import com.hrmanagement.feature.permission.dto.PermissionResponse;
import com.hrmanagement.feature.permission.dto.UpdatePermissionRequest;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;

@RestController
@RequestMapping("/api/v1/permissions")
@Tag(name = "Permission", description = "Endpoints for managing permissions")
public class PermissionController {

    private final PermissionService permissionService;

    private final Messages messages;

    public PermissionController(PermissionService permissionService, Messages messages) {
        this.permissionService = permissionService;
        this.messages = messages;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPaginationDTO>> getAll(@ParameterObject Pageable pageable) {
        ResultPaginationDTO result = permissionService.getAll(pageable);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.permission.list"), result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PermissionResponse>> getById(@PathVariable Long id) {
        PermissionResponse response = permissionService.getById(id);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.permission.get"), response));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PermissionResponse>> create(
            @Valid @RequestBody CreatePermissionRequest request) {
        PermissionResponse response = permissionService.create(request);
        URI location = URI.create("/api/v1/permissions/" + response.id());
        return ResponseEntity.created(location)
                .body(ApiResponse.created(messages.get("success.permission.create"), response));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<PermissionResponse>> update(
            @Valid @RequestBody UpdatePermissionRequest request) {
        PermissionResponse response = permissionService.update(request);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.permission.update"), response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        permissionService.delete(id);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.permission.delete"), null));
    }
}
