package com.hrmanagement.feature.leave.calc;

import com.hrmanagement.feature.holiday.calendar.WorkCalendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.util.constant.DayTypeEnum;
import com.hrmanagement.util.constant.HalfDaySessionEnum;
import com.hrmanagement.util.constant.LeaveDurationTypeEnum;
import com.hrmanagement.util.constant.LeaveTypeEnum;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Rule 5.2 of ADR-005. Default shift 09:00-18:00, break 12:00-13:00, Monday to Friday. */
class LeaveHoursCalculatorTest {

    private static final double DELTA = 0.0001;

    private final AttendanceProperties properties = new AttendanceProperties();
    private final LeaveHoursCalculator calculator = new LeaveHoursCalculator(properties);

    // Mon 2026-12-14 ... Fri 12-18, Sat 12-19, Sun 12-20, Mon 12-21
    private static final LocalDate MON = LocalDate.of(2026, 12, 14);

    private LocalDate day(int offset) {
        return MON.plusDays(offset);
    }

    private LocalTime t(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }

    private LeaveSpan full(LocalDate from, LocalDate to) {
        return new LeaveSpan(LeaveTypeEnum.PAID, LeaveDurationTypeEnum.FULL_DAY, from, to, null, null, null);
    }

    private LeaveSpan half(LocalDate date, HalfDaySessionEnum session) {
        return new LeaveSpan(LeaveTypeEnum.PAID, LeaveDurationTypeEnum.HALF_DAY, date, date, session, null, null);
    }

    private LeaveSpan range(LocalDate from, LocalTime fromTime, LocalDate to, LocalTime toTime) {
        return new LeaveSpan(LeaveTypeEnum.PAID, LeaveDurationTypeEnum.RANGE, from, to, null, fromTime, toTime);
    }

    /** Day types the way WorkCalendar gives them: Mon to Fri work, the rest weekend, plus given holidays. */
    private Map<LocalDate, DayTypeEnum> dayTypes(LocalDate from, LocalDate to, LocalDate... holidays) {
        Set<LocalDate> holidaySet = Set.of(holidays);
        Map<LocalDate, DayTypeEnum> types = new HashMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (holidaySet.contains(d)) {
                types.put(d, DayTypeEnum.HOLIDAY);
            } else if (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
                types.put(d, DayTypeEnum.WEEKEND);
            } else {
                types.put(d, DayTypeEnum.WORKDAY);
            }
        }
        return types;
    }

    @Test
    @DisplayName("RANGE 14:00 on the 1st day to 11:00 on the 3rd day = 4 + 8 + 2 = 14 hours (840 minutes)")
    void range_threeDays_example() {
        LeaveSpan span = range(day(0), t(14, 0), day(2), t(11, 0));

        assertThat(calculator.hoursOn(span, day(0))).isEqualTo(4.0);
        assertThat(calculator.hoursOn(span, day(1))).isEqualTo(8.0);
        assertThat(calculator.hoursOn(span, day(2))).isEqualTo(2.0);
        assertThat(calculator.totalHours(span, dayTypes(day(0), day(2)))).isEqualTo(14.0);
    }

    @Test
    @DisplayName("RANGE over a weekend: Saturday and Sunday cost nothing")
    void range_acrossWeekend_skipsWeekend() {
        // Fri 12-18 15:00 to Mon 12-21 10:00: 3h + 0 + 0 + 1h
        LeaveSpan span = range(day(4), t(15, 0), day(7), t(10, 0));

        assertThat(calculator.totalHours(span, dayTypes(day(4), day(7)))).isEqualTo(4.0);
    }

    @Test
    @DisplayName("FULL_DAY over a holiday in the middle: the holiday costs nothing")
    void fullDay_acrossHoliday_skipsHoliday() {
        // Mon to Fri with Wednesday a holiday: 4 days x 8h
        LeaveSpan span = full(day(0), day(4));

        assertThat(calculator.totalHours(span, dayTypes(day(0), day(4), day(2)))).isEqualTo(32.0);
    }

    @Test
    @DisplayName("RANGE inside one day: break time is not counted (10:00-14:00 = 2 + 1 = 3 hours)")
    void range_oneDay_subtractsBreak() {
        LeaveSpan span = range(day(0), t(10, 0), day(0), t(14, 0));

        assertThat(calculator.totalHours(span, dayTypes(day(0), day(0)))).isEqualTo(3.0);
    }

    @Test
    @DisplayName("RANGE of 30 minutes: 0.5 hour")
    void range_thirtyMinutes() {
        LeaveSpan span = range(day(0), t(9, 0), day(0), t(9, 30));

        assertThat(calculator.hoursOn(span, day(0))).isCloseTo(0.5, within(DELTA));
    }

    @Test
    @DisplayName("HALF_DAY is half of the standard hours, morning or afternoon")
    void halfDay_isHalfOfStandardHours() {
        assertThat(calculator.totalHours(half(day(0), HalfDaySessionEnum.MORNING), dayTypes(day(0), day(0))))
                .isEqualTo(4.0);
        assertThat(calculator.totalHours(half(day(0), HalfDaySessionEnum.AFTERNOON), dayTypes(day(0), day(0))))
                .isEqualTo(4.0);
    }

    @Test
    @DisplayName("HALF_DAY on a weekend is 0 hours")
    void halfDay_onWeekend_isZero() {
        assertThat(calculator.totalHours(half(day(5), HalfDaySessionEnum.MORNING), dayTypes(day(5), day(5))))
                .isZero();
    }

    @Test
    @DisplayName("FULL_DAY for one day is the standard hours")
    void fullDay_oneDay() {
        assertThat(calculator.totalHours(full(day(1), day(1)), dayTypes(day(1), day(1)))).isEqualTo(8.0);
    }

    @Test
    @DisplayName("A request across two months: each day answers for itself")
    void request_acrossMonths_hoursPerDay() {
        // Wed 2026-12-30 to Mon 2027-01-04: Wed, Thu, Fri (01-01 is a holiday), Mon
        LocalDate wed = LocalDate.of(2026, 12, 30);
        LocalDate jan1 = LocalDate.of(2027, 1, 1);
        LocalDate jan4 = LocalDate.of(2027, 1, 4);
        LeaveSpan span = full(wed, jan4);
        Map<LocalDate, DayTypeEnum> types = dayTypes(wed, jan4, jan1);

        assertThat(calculator.hoursOn(span, LocalDate.of(2026, 12, 31))).isEqualTo(8.0);
        assertThat(calculator.hoursOn(span, jan4)).isEqualTo(8.0);
        assertThat(calculator.hoursOn(span, LocalDate.of(2027, 1, 5))).isZero();
        assertThat(calculator.totalHours(span, types)).isEqualTo(24.0);
    }

    @Test
    @DisplayName("slots: a morning and an afternoon half day do not overlap, two mornings do")
    void slots_halfDays() {
        TimeSlot morning = calculator.slotOn(half(day(0), HalfDaySessionEnum.MORNING), day(0));
        TimeSlot afternoon = calculator.slotOn(half(day(0), HalfDaySessionEnum.AFTERNOON), day(0));

        assertThat(morning.overlaps(afternoon)).isFalse();
        assertThat(morning.overlaps(morning)).isTrue();
        assertThat(calculator.slotOn(half(day(0), HalfDaySessionEnum.MORNING), day(1))).isNull();
    }
}
