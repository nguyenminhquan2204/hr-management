package com.hrmanagement.feature.leave.balance;

/** Annual leave balance (ADR-005, phase 4). Used by the leave API and by the statistic module. */
public interface LeaveBalanceService {

    /** Balance of a user for a calendar year. The caller must make sure the user exists. */
    LeaveBalance getBalance(Long userId, int year);

    /**
     * Hours a user may take in a year: granted plus adjusted, before any leave is used. One query on the
     * ledger only. The daily summary job uses it to spend the balance day by day.
     */
    double entitledHours(Long userId, int year);
}
