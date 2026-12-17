package com.hrmanagement.feature.role;

import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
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
import com.hrmanagement.feature.role.dto.CreateRoleRequest;
import com.hrmanagement.feature.role.dto.RoleResponse;
import com.hrmanagement.feature.role.dto.UpdateRoleRequest;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/roles")
@Tag(name = "Role", description = "Endpoints for managing roles")
public class RoleController {

    private final RoleService roleService;

    private final Messages messages;

    public RoleController(RoleService roleService, Messages messages) {
        this.roleService = roleService;
        this.messages = messages;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPaginationDTO>> getAll(@ParameterObject Pageable pageable) {
        ResultPaginationDTO result = roleService.getAll(pageable);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.role.list"), result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RoleResponse>> getById(@PathVariable Long id) {
        RoleResponse response = roleService.getById(id);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.role.get"), response));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RoleResponse>> create(
            @Valid @RequestBody CreateRoleRequest request) {
        RoleResponse response = roleService.create(request);
        URI location = URI.create("/api/v1/roles/" + response.id());
        return ResponseEntity.created(location)
                .body(ApiResponse.created(messages.get("success.role.create"), response));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<RoleResponse>> update(
            @Valid @RequestBody UpdateRoleRequest request) {
        RoleResponse response = roleService.update(request);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.role.update"), response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        roleService.delete(id);
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.role.delete"), null));
    }
}
