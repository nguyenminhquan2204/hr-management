package com.hrmanagement.feature.leave.balance;

/**
 * Source of the leave a user has already used. Owned by {@code leave}, implemented by {@code statistic}
 * (it reads the daily summaries), so {@code leave} never touches the statistic repository (ADR-005, section 8).
 */
public interface LeaveUsageProvider {

    /** Paid leave hours that were really taken from the balance, summed over a calendar year. */
    double paidLeaveHours(Long userId, int year);
}
