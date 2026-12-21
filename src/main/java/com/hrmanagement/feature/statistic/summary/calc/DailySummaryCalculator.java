package com.hrmanagement.feature.statistic.summary.calc;

import java.time.LocalTime;

import org.springframework.stereotype.Component;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.util.constant.DayTypeEnum;

/**
 * Pure calculation of one day (ADR-005, rules 3.1 to 3.3 and 3.5).
 * No database access: takes the day type, the check times and the approved leave of that day,
 * returns the numbers. Overtime comes from approved overtime requests, never from the check times (rule 3.4).
 */
@Component
public class DailySummaryCalculator {

    private static final double SECONDS_PER_HOUR = 3600.0;

    private final AttendanceProperties properties;

    public DailySummaryCalculator(AttendanceProperties properties) {
        this.properties = properties;
    }

    /** A day without any approved leave request. */
    public DailySummaryResult calculate(DayTypeEnum dayType, LocalTime checkIn, LocalTime checkOut) {
        return calculate(dayType, checkIn, checkOut, DayLeave.NONE, 0);
    }

    /**
     * @param dayType         kind of day; anything but WORKDAY gives all zeros
     * @param checkIn         check-in time, or null
     * @param checkOut        check-out time, or null
     * @param leave           hours of APPROVED leave requests on this day (pending ones are not passed in)
     * @param paidBalanceLeft paid leave still available in the year before this day
     */
    public DailySummaryResult calculate(DayTypeEnum dayType, LocalTime checkIn, LocalTime checkOut,
            DayLeave leave, double paidBalanceLeft) {
        return calculate(dayType, checkIn, checkOut, leave, paidBalanceLeft, 0);
    }

    /**
     * Same as above, with the hours of APPROVED overtime requests of the day. Overtime is added on any kind of
     * day (weekend and holiday too) and never covers a missing hour of the same day (rule 3.4).
     */
    public DailySummaryResult calculate(DayTypeEnum dayType, LocalTime checkIn, LocalTime checkOut,
            DayLeave leave, double paidBalanceLeft, double overtimeHours) {
        double overtime = round(overtimeHours);
        if (dayType != DayTypeEnum.WORKDAY) {
            return DailySummaryResult.empty().withOvertime(overtime);
        }
        boolean hasBoth = checkIn != null && checkOut != null;
        boolean isOrdered = hasBoth && !checkOut.isBefore(checkIn);

        double worked = isOrdered ? workedHours(checkIn, checkOut) : 0;
        // Paid leave takes what the balance allows, the rest of a PAID request becomes unpaid
        double paid = Math.min(leave.paidHours(), Math.max(0, paidBalanceLeft));
        double unpaidFromRequests = leave.unpaidHours() + (leave.paidHours() - paid);
        // Missing hours that no request covers count as unpaid too (rule 3.5)
        double uncovered = Math.max(0, properties.standardHours() - worked - leave.totalHours());
        boolean isLate = checkIn != null && checkIn.isAfter(properties.getWorkStartTime());
        boolean isEarlyLeave = checkOut != null && checkOut.isBefore(properties.getWorkEndTime());
        // Only one of the two times, or check-out before check-in: the day cannot be trusted
        boolean isIncomplete = (checkIn == null) != (checkOut == null) || (hasBoth && !isOrdered);

        return new DailySummaryResult(round(worked), overtime, round(paid), round(unpaidFromRequests + uncovered),
                isLate, isEarlyLeave, isIncomplete);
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
