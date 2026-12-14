package com.hrmanagement.feature.leave;

/** Annual leave balance (ADR-005, phase 4). Used by the leave API and by the statistic module. */
public interface LeaveBalanceService {

    /** Balance of a user for a calendar year. The caller must make sure the user exists. */
    LeaveBalance getBalance(Long userId, int year);
}
