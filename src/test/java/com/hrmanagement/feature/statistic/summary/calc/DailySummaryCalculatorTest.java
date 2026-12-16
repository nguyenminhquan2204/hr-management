package com.hrmanagement.feature.statistic.summary.calc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Rules 3.1, 3.2, 3.3 and 3.5 of ADR-005 (phase 2: no leave requests). Default shift 09:00-18:00, break 12:00-13:00. */
class DailySummaryCalculatorTest {

    private static final double DELTA = 0.0001;

    private final AttendanceProperties properties = new AttendanceProperties();
    private final DailySummaryCalculator calculator = new DailySummaryCalculator(properties);

    private DailySummaryResult workday(LocalTime in, LocalTime out) {
        return calculator.calculate(DayTypeEnum.WORKDAY, in, out);
    }

    private LocalTime t(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }

    // ========== worked hours (3.1) ==========

    @Test
    @DisplayName("early in, late out (08:50-18:10): only the shift counts, 8 hours, nothing missing")
    void earlyInLateOut_countsOnlyShift() {
        DailySummaryResult r = workday(t(8, 50), t(18, 10));

        assertThat(r.workedHours()).isEqualTo(8.0);
        assertThat(r.unpaidLeaveHours()).isZero();
        assertThat(r.isLate()).isFalse();
        assertThat(r.isEarlyLeave()).isFalse();
        assertThat(r.isIncomplete()).isFalse();
    }

    @Test
    @DisplayName("late in (09:20-18:00): 7h40, late, 20 minutes unpaid")
    void lateIn_countsLateAndUnpaid() {
        DailySummaryResult r = workday(t(9, 20), t(18, 0));

        assertThat(r.workedHours()).isCloseTo(7.6667, within(DELTA));
        assertThat(r.unpaidLeaveHours()).isCloseTo(0.3333, within(DELTA));
        assertThat(r.isLate()).isTrue();
        assertThat(r.isEarlyLeave()).isFalse();
    }

    @Test
    @DisplayName("early out (09:00-17:00): 7 hours, early leave, 1 hour unpaid")
    void earlyOut_countsEarlyLeaveAndUnpaid() {
        DailySummaryResult r = workday(t(9, 0), t(17, 0));

        assertThat(r.workedHours()).isEqualTo(7.0);
        assertThat(r.unpaidLeaveHours()).isEqualTo(1.0);
        assertThat(r.isEarlyLeave()).isTrue();
        assertThat(r.isLate()).isFalse();
    }

    @Test
    @DisplayName("exactly 09:00 and 18:00: not late, not early, 8 hours")
    void exactBoundaries_notLateNotEarly() {
        DailySummaryResult r = workday(t(9, 0), t(18, 0));

        assertThat(r.workedHours()).isEqualTo(8.0);
        assertThat(r.isLate()).isFalse();
        assertThat(r.isEarlyLeave()).isFalse();
    }

    @Test
    @DisplayName("one minute late (09:01) is late")
    void oneMinuteLate_isLate() {
        assertThat(workday(t(9, 1), t(18, 0)).isLate()).isTrue();
    }

    @Test
    @DisplayName("one minute early out (17:59) is early leave")
    void oneMinuteEarlyOut_isEarlyLeave() {
        assertThat(workday(t(9, 0), t(17, 59)).isEarlyLeave()).isTrue();
    }

    @Test
    @DisplayName("leaving before the break (09:00-11:30): 2.5 hours, break not subtracted")
    void outBeforeBreak_noBreakSubtracted() {
        assertThat(workday(t(9, 0), t(11, 30)).workedHours()).isEqualTo(2.5);
    }

    @Test
    @DisplayName("leaving in the middle of the break (09:00-12:30): 3 hours, half the break not counted")
    void outDuringBreak_onlyBreakPartSubtracted() {
        assertThat(workday(t(9, 0), t(12, 30)).workedHours()).isEqualTo(3.0);
    }

    @Test
    @DisplayName("arriving after the break (13:30-18:00): 4.5 hours")
    void inAfterBreak_noBreakSubtracted() {
        DailySummaryResult r = workday(t(13, 30), t(18, 0));

        assertThat(r.workedHours()).isEqualTo(4.5);
        assertThat(r.unpaidLeaveHours()).isEqualTo(3.5);
        assertThat(r.isLate()).isTrue();
    }

    @Test
    @DisplayName("works entirely outside the shift (19:00-21:00): 0 hours, whole day unpaid")
    void outsideShift_zeroWorked() {
        DailySummaryResult r = workday(t(19, 0), t(21, 0));

        assertThat(r.workedHours()).isZero();
        assertThat(r.unpaidLeaveHours()).isEqualTo(8.0);
    }

    // ========== missing data (3.5) ==========

    @Test
    @DisplayName("no attendance: absent all day = 8 hours unpaid, late and early are false, not incomplete")
    void noAttendance_absentAllDay() {
        DailySummaryResult r = workday(null, null);

        assertThat(r.workedHours()).isZero();
        assertThat(r.unpaidLeaveHours()).isEqualTo(8.0);
        assertThat(r.isLate()).isFalse();
        assertThat(r.isEarlyLeave()).isFalse();
        assertThat(r.isIncomplete()).isFalse();
    }

    @Test
    @DisplayName("forgot check-out: worked 0, 8 hours unpaid, incomplete")
    void missingCheckOut_incompleteAndFullUnpaid() {
        DailySummaryResult r = workday(t(9, 0), null);

        assertThat(r.workedHours()).isZero();
        assertThat(r.unpaidLeaveHours()).isEqualTo(8.0);
        assertThat(r.isIncomplete()).isTrue();
        assertThat(r.isLate()).isFalse();
        assertThat(r.isEarlyLeave()).isFalse();
    }

    @Test
    @DisplayName("late check-in and forgot check-out: still counted late")
    void missingCheckOut_lateStillCounted() {
        assertThat(workday(t(9, 30), null).isLate()).isTrue();
    }

    @Test
    @DisplayName("check-out without check-in: incomplete, early leave counted when before 18:00")
    void missingCheckIn_incomplete() {
        DailySummaryResult r = workday(null, t(17, 0));

        assertThat(r.isIncomplete()).isTrue();
        assertThat(r.workedHours()).isZero();
        assertThat(r.isEarlyLeave()).isTrue();
        assertThat(r.isLate()).isFalse();
    }

    @Test
    @DisplayName("check-out before check-in (bad data): worked 0, incomplete")
    void outBeforeIn_incomplete() {
        DailySummaryResult r = workday(t(10, 0), t(9, 0));

        assertThat(r.workedHours()).isZero();
        assertThat(r.isIncomplete()).isTrue();
    }

    // ========== non-working days ==========

    @Test
    @DisplayName("weekend: every number is 0 and flags are false, even with check-in and out")
    void weekend_allZero() {
        DailySummaryResult r = calculator.calculate(DayTypeEnum.WEEKEND, t(10, 0), t(12, 0));

        assertThat(r).isEqualTo(DailySummaryResult.empty());
    }

    @Test
    @DisplayName("holiday: every number is 0, no unpaid leave for not coming")
    void holiday_allZero() {
        assertThat(calculator.calculate(DayTypeEnum.HOLIDAY, null, null))
                .isEqualTo(DailySummaryResult.empty());
    }

    // ========== config ==========

    @Test
    @DisplayName("follows the shift config: 08:00-17:00 with a 30 minute break is 8.5 hours")
    void customShift_followsConfig() {
        properties.setWorkStartTime(t(8, 0));
        properties.setWorkEndTime(t(17, 0));
        properties.setBreakStartTime(t(12, 0));
        properties.setBreakEndTime(t(12, 30));

        DailySummaryResult r = workday(t(8, 0), t(17, 0));

        assertThat(r.workedHours()).isEqualTo(8.5);
        assertThat(r.unpaidLeaveHours()).isZero();
        assertThat(workday(null, null).unpaidLeaveHours()).isEqualTo(8.5);
    }

    @Test
    @DisplayName("leave and overtime are 0 in phase 2")
    void leaveAndOvertime_areZero() {
        DailySummaryResult r = workday(t(9, 20), t(19, 0));

        assertThat(r.paidLeaveHours()).isZero();
        assertThat(r.overtimeHours()).isZero();
    }
}
