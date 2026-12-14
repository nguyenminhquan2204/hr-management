package com.hrmanagement.feature.statistic.summary;

import java.time.LocalTime;

import org.springframework.stereotype.Component;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.util.constant.DayTypeEnum;

/**
 * Pure calculation of one day (ADR-005, rules 3.1 to 3.3 and 3.5 without leave requests).
 * No database access: takes the day type and the check times, returns the numbers.
 * Phase 2 has no leave or overtime requests yet, so paid leave and overtime are always 0
 * and every missing hour of a working day counts as unpaid leave.
 */
@Component
public class DailySummaryCalculator {

    private static final double SECONDS_PER_HOUR = 3600.0;

    private final AttendanceProperties properties;

    public DailySummaryCalculator(AttendanceProperties properties) {
        this.properties = properties;
    }

    /**
     * @param dayType  kind of day; anything but WORKDAY gives all zeros
     * @param checkIn  check-in time, or null
     * @param checkOut check-out time, or null
     */
    public DailySummaryResult calculate(DayTypeEnum dayType, LocalTime checkIn, LocalTime checkOut) {
        if (dayType != DayTypeEnum.WORKDAY) {
            return DailySummaryResult.empty();
        }
        boolean hasBoth = checkIn != null && checkOut != null;
        boolean isOrdered = hasBoth && !checkOut.isBefore(checkIn);

        double worked = isOrdered ? workedHours(checkIn, checkOut) : 0;
        double unpaid = Math.max(0, properties.standardHours() - worked);
        boolean isLate = checkIn != null && checkIn.isAfter(properties.getWorkStartTime());
        boolean isEarlyLeave = checkOut != null && checkOut.isBefore(properties.getWorkEndTime());
        // Only one of the two times, or check-out before check-in: the day cannot be trusted
        boolean isIncomplete = (checkIn == null) != (checkOut == null) || (hasBoth && !isOrdered);

        return new DailySummaryResult(round(worked), 0, 0, round(unpaid), isLate, isEarlyLeave, isIncomplete);
    }

    // Time inside the shift only (early check-in and late check-out do not count), minus the break
    private double workedHours(LocalTime checkIn, LocalTime checkOut) {
        long inShift = overlapSeconds(checkIn, checkOut,
                properties.getWorkStartTime(), properties.getWorkEndTime());
        long inBreak = overlapSeconds(checkIn, checkOut,
                properties.getBreakStartTime(), properties.getBreakEndTime());
        return (inShift - inBreak) / SECONDS_PER_HOUR;
    }

    private long overlapSeconds(LocalTime startA, LocalTime endA, LocalTime startB, LocalTime endB) {
        int start = Math.max(startA.toSecondOfDay(), startB.toSecondOfDay());
        int end = Math.min(endA.toSecondOfDay(), endB.toSecondOfDay());
        return Math.max(0, end - start);
    }

    // 4 decimals keeps stored values clean (20 minutes = 0.3333 hours)
    private double round(double hours) {
        return Math.round(hours * 10_000) / 10_000.0;
    }
}
