package com.hrmanagement.feature.statistic.dto;

import java.time.LocalDate;

/**
 * Monthly attendance statistics of one user (ADR-005, phase 3). Units are working HOURS.
 * A field whose phase is not built yet (overtime) is null, not 0, so a client does not read it as "no overtime".
 *
 * @param asOfDate newest day of this month that has a summary, null when the month has none
 */
public record AttendanceStatisticsResponse(
        Long userId,
        String month,
        int year,
        LocalDate asOfDate,
        double workedHours,
        Double overtimeHours,
        Double paidLeaveHours,
        double unpaidLeaveHours,
        Double remainingLeaveHours,
        Integer leaveRequestCount,
        long lateCount,
        long earlyLeaveCount,
        long incompleteDays) {
}
