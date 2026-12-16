package com.hrmanagement.feature.leave.entitlement.dto;

import com.hrmanagement.feature.leave.balance.LeaveBalance;

import java.util.List;

/** Balance of one user for one year plus the ledger lines behind it. Units are working hours. */
public record LeaveLedgerResponse(
        Long userId,
        int year,
        double grantedHours,
        double adjustedHours,
        double usedHours,
        double remainingHours,
        boolean defaultGrantApplied,
        List<LeaveEntitlementResponse> entries
) {
    public static LeaveLedgerResponse of(LeaveBalance balance, List<LeaveEntitlementResponse> entries) {
        return new LeaveLedgerResponse(
                balance.userId(),
                balance.year(),
                balance.grantedHours(),
                balance.adjustedHours(),
                balance.usedHours(),
                balance.remainingHours(),
                balance.defaultGrantApplied(),
                entries
        );
    }
}
