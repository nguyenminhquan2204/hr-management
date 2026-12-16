package com.hrmanagement.feature.leave.entitlement.dto;

import com.hrmanagement.feature.leave.entitlement.LeaveEntitlement;
import com.hrmanagement.util.constant.LeaveEntitlementKindEnum;

import java.time.Instant;

public record LeaveEntitlementResponse(
        Long id,
        Long userId,
        int year,
        LeaveEntitlementKindEnum kind,
        double hours,
        String note,
        Instant createdAt,
        Long createdBy
) {
    public static LeaveEntitlementResponse fromEntity(LeaveEntitlement entitlement) {
        return new LeaveEntitlementResponse(
                entitlement.getId(),
                entitlement.getUser().getId(),
                entitlement.getLeaveYear(),
                entitlement.getKind(),
                entitlement.getHours(),
                entitlement.getNote(),
                entitlement.getCreatedAt(),
                entitlement.getCreatedBy()
        );
    }
}
