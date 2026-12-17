package com.hrmanagement.feature.leave.request;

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
import com.hrmanagement.feature.leave.request.dto.CreateLeaveRequestRequest;
import com.hrmanagement.feature.leave.request.dto.LeaveRequestFilterRequest;
import com.hrmanagement.feature.leave.request.dto.LeaveRequestResponse;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/leave-requests")
@Tag(name = "Leave Request", description = "Create, list, cancel, approve and reject leave requests")
public class LeaveRequestController {

    private final LeaveRequestService leaveRequestService;

    private final Messages messages;

    public LeaveRequestController(LeaveRequestService leaveRequestService, Messages messages) {
        this.messages = messages;
        this.leaveRequestService = leaveRequestService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LeaveRequestResponse>> create(
            @Valid @RequestBody CreateLeaveRequestRequest request) {
        LeaveRequestResponse response = leaveRequestService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/leave-requests/" + response.id()))
                .body(ApiResponse.created(messages.get("success.leave.create"), response));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<ResultPaginationDTO>> getMine(
            LeaveRequestFilterRequest filter,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(
                "Leave requests retrieved successfully", leaveRequestService.getMine(filter, pageable)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ResultPaginationDTO>> getAll(
            LeaveRequestFilterRequest filter,
            @ParameterObject @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(
                "Leave requests retrieved successfully", leaveRequestService.getAll(filter, pageable)));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<LeaveRequestResponse>> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Leave request cancelled successfully", leaveRequestService.cancel(id)));
    }

    @PutMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<LeaveRequestResponse>> approve(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Leave request approved successfully", leaveRequestService.approve(id)));
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<LeaveRequestResponse>> reject(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Leave request rejected successfully", leaveRequestService.reject(id)));
    }
}
