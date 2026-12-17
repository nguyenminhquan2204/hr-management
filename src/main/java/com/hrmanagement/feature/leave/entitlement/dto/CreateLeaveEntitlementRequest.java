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
        @NotNull(message = "{validation.entitlement.userId.required}") Long userId,
        @NotNull(message = "{validation.year.required}")
        @Min(value = 2000, message = "{validation.year.min}")
        @Max(value = 2100, message = "{validation.year.max}") Integer year,
        @NotNull(message = "{validation.entitlement.kind.required}") LeaveEntitlementKindEnum kind,
        @NotNull(message = "{validation.hours.required}")
        @DecimalMin(value = "-1000", message = "{validation.hours.min}")
        @DecimalMax(value = "1000", message = "{validation.hours.max}") Double hours,
        @Size(max = 255, message = "{validation.note.max}") String note
) {
}
