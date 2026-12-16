package com.hrmanagement.feature.leave.entitlement.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.hrmanagement.util.constant.LeaveEntitlementKindEnum;

/**
 * Adds one line to the leave ledger. Rules that depend on {@code kind} (GRANT must be positive,
 * ADJUST needs a note and a non-zero value) are checked in the service.
 */
public record CreateLeaveEntitlementRequest(
        @NotNull(message = "User id must not be null") Long userId,
        @NotNull(message = "Year must not be null")
        @Min(value = 2000, message = "Year must be 2000 or later")
        @Max(value = 2100, message = "Year must be 2100 or earlier") Integer year,
        @NotNull(message = "Kind must not be null (GRANT or ADJUST)") LeaveEntitlementKindEnum kind,
        @NotNull(message = "Hours must not be null")
        @DecimalMin(value = "-1000", message = "Hours must be at least -1000")
        @DecimalMax(value = "1000", message = "Hours must be at most 1000") Double hours,
        @Size(max = 255, message = "Note must be at most 255 characters") String note
) {
}
