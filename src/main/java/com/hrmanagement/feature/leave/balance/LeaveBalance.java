package com.hrmanagement.feature.leave.balance;

import com.hrmanagement.feature.leave.entitlement.LeaveEntitlement;

import com.hrmanagement.util.constant.LeaveEntitlementKindEnum;

import java.util.List;

/**
 * Annual leave balance of one user for one year, in working hours (ADR-005, 3.7).
 * {@code remainingHours = grantedHours + adjustedHours - usedHours}. It can be negative only when
 * an ADJUST line is too large. Unused leave is not carried to the next year.
 *
 * @param defaultGrantApplied true when the year has no GRANT line and the default annual hours were used
 */
public record LeaveBalance(
        Long userId,
        int year,
        double grantedHours,
        double adjustedHours,
        double usedHours,
        double remainingHours,
        boolean defaultGrantApplied) {

    /** Pure calculation, no database. Only the lines of this user and this year must be passed in. */
    public static LeaveBalance calculate(Long userId, int year, List<LeaveEntitlement> lines,
            double defaultAnnualHours, double usedHours) {
        double granted = 0;
        double adjusted = 0;
        boolean hasGrant = false;
        for (LeaveEntitlement line : lines) {
            if (line.getKind() == LeaveEntitlementKindEnum.GRANT) {
                granted += line.getHours();
                hasGrant = true;
            } else {
                adjusted += line.getHours();
            }
        }
        if (!hasGrant) {
            granted = defaultAnnualHours;
        }
        double remaining = granted + adjusted - usedHours;
        return new LeaveBalance(userId, year, round(granted), round(adjusted), round(usedHours),
                round(remaining), !hasGrant);
    }

    // Same 4-decimal rounding as the daily summaries: removes floating point noise like 95.9999999
    private static double round(double value) {
        return Math.round(value * 10_000d) / 10_000d;
    }
}
