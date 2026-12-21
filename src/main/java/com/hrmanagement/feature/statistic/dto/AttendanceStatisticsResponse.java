package com.hrmanagement.feature.statistic.dto;

import java.time.LocalDate;

/**
 * Monthly attendance statistics of one user (ADR-005, phase 3). Units are working HOURS.
 * Every field has data since phase 6.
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
