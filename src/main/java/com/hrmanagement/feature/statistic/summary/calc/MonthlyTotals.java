package com.hrmanagement.feature.statistic.summary.calc;

import java.time.LocalDate;

/**
 * Result of the one-query monthly aggregate on attendance_daily_summaries.
 * The SUMs are never null (COALESCE), asOfDate is null when there is no row.
 */
public record MonthlyTotals(
        double workedHours,
        double overtimeHours,
        double paidLeaveHours,
        double unpaidLeaveHours,
        long lateCount,
        long earlyLeaveCount,
        long incompleteDays,
        LocalDate asOfDate) {
}
