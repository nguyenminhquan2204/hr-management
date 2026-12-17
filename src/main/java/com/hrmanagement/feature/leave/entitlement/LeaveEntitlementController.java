package com.hrmanagement.feature.leave.entitlement;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hrmanagement.config.i18n.Messages;
import com.hrmanagement.dto.ApiResponse;
import com.hrmanagement.feature.leave.entitlement.dto.CreateLeaveEntitlementRequest;
import com.hrmanagement.feature.leave.entitlement.dto.LeaveEntitlementResponse;
import com.hrmanagement.feature.leave.entitlement.dto.LeaveLedgerResponse;

@RestController
@RequestMapping("/api/v1/leave-entitlements")
@Tag(name = "Leave Entitlement", description = "Annual leave ledger (grant, adjust, balance)")
public class LeaveEntitlementController {

    private final LeaveEntitlementService leaveEntitlementService;

    private final Messages messages;

    public LeaveEntitlementController(LeaveEntitlementService leaveEntitlementService, Messages messages) {
        this.messages = messages;
        this.leaveEntitlementService = leaveEntitlementService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LeaveEntitlementResponse>> create(
            @Valid @RequestBody CreateLeaveEntitlementRequest request) {
        return ResponseEntity.status(201).body(ApiResponse.created(
                messages.get("success.entitlement.create"), leaveEntitlementService.create(request)));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<LeaveLedgerResponse>> getMine(
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.entitlement.ledger"), leaveEntitlementService.getMyLedger(year)));
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<ApiResponse<LeaveLedgerResponse>> getByUser(
            @PathVariable Long userId, @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(ApiResponse.success(
                messages.get("success.entitlement.ledger"), leaveEntitlementService.getLedger(userId, year)));
    }
}
