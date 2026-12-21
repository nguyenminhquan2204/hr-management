package com.hrmanagement.feature.statistic.summary.calc;

/** Numbers for one user and one day. All durations are in working hours. */
public record DailySummaryResult(
        double workedHours,
        double overtimeHours,
        double paidLeaveHours,
        double unpaidLeaveHours,
        boolean isLate,
        boolean isEarlyLeave,
        boolean isIncomplete
) {
    /** Non-working day: every number is zero. */
    public static DailySummaryResult empty() {
        return new DailySummaryResult(0, 0, 0, 0, false, false, false);
    }

    /** The same numbers with another overtime value. Used for a day off that has approved overtime. */
    public DailySummaryResult withOvertime(double hours) {
        return new DailySummaryResult(workedHours, hours, paidLeaveHours, unpaidLeaveHours,
                isLate, isEarlyLeave, isIncomplete);
    }
}
