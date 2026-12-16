package com.hrmanagement.feature.leave.calc;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.util.constant.DayTypeEnum;
import com.hrmanagement.util.constant.HalfDaySessionEnum;

/**
 * Pure calculation: turns a leave request into working hours for each day (ADR-005, 5.2).
 * No database access. The caller says which days are working days.
 * Weekends and holidays inside the request cost nothing.
 */
@Component
public class LeaveHoursCalculator {

    private static final double SECONDS_PER_HOUR = 3600.0;

    private final AttendanceProperties properties;

    public LeaveHoursCalculator(AttendanceProperties properties) {
        this.properties = properties;
    }

    /** Hours the request takes from the given date. 0 when the date is outside the request. */
    public double hoursOn(LeaveSpan span, LocalDate date) {
        if (date.isBefore(span.fromDate()) || date.isAfter(span.toDate())) {
            return 0;
        }
        return switch (span.durationType()) {
            case FULL_DAY -> properties.standardHours();
            case HALF_DAY -> properties.standardHours() / 2;
            case RANGE -> rangeHours(slotOn(span, date));
        };
    }

    /** Sum of {@link #hoursOn} over the working days of the request. */
    public double totalHours(LeaveSpan span, Map<LocalDate, DayTypeEnum> dayTypes) {
        double total = 0;
        for (LocalDate day = span.fromDate(); !day.isAfter(span.toDate()); day = day.plusDays(1)) {
            if (dayTypes.get(day) == DayTypeEnum.WORKDAY) {
                total += hoursOn(span, day);
            }
        }
        return round(total);
    }

    /**
     * Time of the day the request covers, or null when the date is outside it.
     * Does not look at weekends or holidays. A half day uses the morning (shift start to break start)
     * or the afternoon (break end to shift end), so a morning and an afternoon request do not overlap.
     */
    public TimeSlot slotOn(LeaveSpan span, LocalDate date) {
        if (date.isBefore(span.fromDate()) || date.isAfter(span.toDate())) {
            return null;
        }
        LocalTime shiftStart = properties.getWorkStartTime();
        LocalTime shiftEnd = properties.getWorkEndTime();
        return switch (span.durationType()) {
            case FULL_DAY -> new TimeSlot(shiftStart, shiftEnd);
            case HALF_DAY -> span.halfDaySession() == HalfDaySessionEnum.MORNING
                    ? new TimeSlot(shiftStart, properties.getBreakStartTime())
                    : new TimeSlot(properties.getBreakEndTime(), shiftEnd);
            case RANGE -> new TimeSlot(
                    date.equals(span.fromDate()) ? span.fromTime() : shiftStart,
                    date.equals(span.toDate()) ? span.toTime() : shiftEnd);
        };
    }

    // Part inside the shift, minus the part inside the break
    private double rangeHours(TimeSlot slot) {
        long inShift = overlapSeconds(slot, properties.getWorkStartTime(), properties.getWorkEndTime());
        long inBreak = overlapSeconds(slot, properties.getBreakStartTime(), properties.getBreakEndTime());
        return (inShift - inBreak) / SECONDS_PER_HOUR;
    }

    private long overlapSeconds(TimeSlot slot, LocalTime start, LocalTime end) {
        int from = Math.max(slot.start().toSecondOfDay(), start.toSecondOfDay());
        int to = Math.min(slot.end().toSecondOfDay(), end.toSecondOfDay());
        return Math.max(0, to - from);
    }

    // 4 decimals keeps values clean, like the daily summary
    private double round(double hours) {
        return Math.round(hours * 10_000) / 10_000.0;
    }
}
