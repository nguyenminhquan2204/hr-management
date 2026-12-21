package com.hrmanagement.feature.overtime;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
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
import com.hrmanagement.feature.overtime.dto.CreateOvertimeRequestRequest;
import com.hrmanagement.feature.overtime.dto.OvertimeRequestFilterRequest;
import com.hrmanagement.feature.overtime.dto.OvertimeRequestResponse;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/overtime-requests")
@Tag(name = "Overtime Request", description = "Create, list, cancel, approve and reject overtime requests")
public class OvertimeRequestController {

    private final OvertimeRequestService overtimeRequestService;
    private final Messages messages;

    public OvertimeRequestController(OvertimeRequestService overtimeRequestService, Messages messages) {
        this.overtimeRequestService = overtimeRequestService;
        this.messages = messages;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<OvertimeRequestResponse>> create(
            @Valid @RequestBody CreateOvertimeRequestRequest request) {
        OvertimeRequestResponse response = overtimeRequestService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/overtime-requests/" + response.id()))
                .body(ApiResponse.created(messages.get("success.overtime.create"), response));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<ResultPaginationDTO>> getMine(
            OvertimeRequestFilterRequest filter,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.overtime.list"), overtimeRequestService.getMine(filter, pageable)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPaginationDTO>> getAll(
            OvertimeRequestFilterRequest filter,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.overtime.list"), overtimeRequestService.getAll(filter, pageable)));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<OvertimeRequestResponse>> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.overtime.cancel"), overtimeRequestService.cancel(id)));
    }

    @PutMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<OvertimeRequestResponse>> approve(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.overtime.approve"), overtimeRequestService.approve(id)));
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<OvertimeRequestResponse>> reject(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.overtime.reject"), overtimeRequestService.reject(id)));
    }
}
