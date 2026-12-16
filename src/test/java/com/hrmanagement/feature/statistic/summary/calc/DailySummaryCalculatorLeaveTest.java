package com.hrmanagement.feature.statistic.summary.calc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Rule 3.5 of ADR-005 with approved leave. Standard day S = 8 hours (09:00-18:00, break 12:00-13:00). */
class DailySummaryCalculatorLeaveTest {

    private static final double DELTA = 0.0001;

    private final DailySummaryCalculator calculator = new DailySummaryCalculator(new AttendanceProperties());

    private DailySummaryResult workday(LocalTime in, LocalTime out, DayLeave leave, double balance) {
        return calculator.calculate(DayTypeEnum.WORKDAY, in, out, leave, balance);
    }

    private LocalTime t(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }

    @Test
    @DisplayName("PAID full day with enough balance: 8 paid, nothing unpaid")
    void paidFullDay_enoughBalance() {
        DailySummaryResult r = workday(null, null, new DayLeave(8, 0), 40);

        assertThat(r.paidLeaveHours()).isEqualTo(8.0);
        assertThat(r.unpaidLeaveHours()).isZero();
        assertThat(r.workedHours()).isZero();
        assertThat(r.isIncomplete()).isFalse();
    }

    @Test
    @DisplayName("PAID full day with only 3 hours of balance: 3 paid, 5 unpaid")
    void paidFullDay_balanceRunsOut() {
        DailySummaryResult r = workday(null, null, new DayLeave(8, 0), 3);

        assertThat(r.paidLeaveHours()).isEqualTo(3.0);
        assertThat(r.unpaidLeaveHours()).isEqualTo(5.0);
    }

    @Test
    @DisplayName("PAID with no balance left: all unpaid")
    void paid_noBalance_allUnpaid() {
        DailySummaryResult r = workday(null, null, new DayLeave(8, 0), 0);

        assertThat(r.paidLeaveHours()).isZero();
        assertThat(r.unpaidLeaveHours()).isEqualTo(8.0);
    }

    @Test
    @DisplayName("a negative balance (ADJUST too big) gives no paid leave and no negative number")
    void paid_negativeBalance_treatedAsZero() {
        DailySummaryResult r = workday(null, null, new DayLeave(8, 0), -4);

        assertThat(r.paidLeaveHours()).isZero();
        assertThat(r.unpaidLeaveHours()).isEqualTo(8.0);
    }

    @Test
    @DisplayName("UNPAID request never touches the balance")
    void unpaidRequest_ignoresBalance() {
        DailySummaryResult r = workday(null, null, new DayLeave(0, 8), 96);

        assertThat(r.paidLeaveHours()).isZero();
        assertThat(r.unpaidLeaveHours()).isEqualTo(8.0);
    }

    @Test
    @DisplayName("paid half day and work the other half: nothing uncovered (the 240-minute example)")
    void paidHalfDay_andWorkOtherHalf() {
        // Morning leave, works 13:00-18:00 = 5h, leave 4h: 8 - 5 - 4 < 0, so uncovered 0
        DailySummaryResult r = workday(t(13, 0), t(18, 0), new DayLeave(4, 0), 40);

        assertThat(r.paidLeaveHours()).isEqualTo(4.0);
        assertThat(r.unpaidLeaveHours()).isZero();
        assertThat(r.workedHours()).isEqualTo(5.0);
    }

    @Test
    @DisplayName("paid half day, but 1 hour of the working part is missing: 1 hour unpaid on top")
    void paidHalfDay_missingHourUncovered() {
        // Afternoon leave 4h, works 09:00-12:00 = 3h: 8 - 3 - 4 = 1 uncovered
        DailySummaryResult r = workday(t(9, 0), t(12, 0), new DayLeave(4, 0), 40);

        assertThat(r.paidLeaveHours()).isEqualTo(4.0);
        assertThat(r.unpaidLeaveHours()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("PAID and UNPAID requests on the same day add up")
    void paidAndUnpaid_sameDay() {
        DailySummaryResult r = workday(null, null, new DayLeave(4, 4), 40);

        assertThat(r.paidLeaveHours()).isEqualTo(4.0);
        assertThat(r.unpaidLeaveHours()).isEqualTo(4.0);
    }

    @Test
    @DisplayName("late without a request: lateness is unpaid. With a leave request for the morning: not unpaid, still counted late")
    void late_withAndWithoutRequest() {
        DailySummaryResult without = workday(t(9, 20), t(18, 0), DayLeave.NONE, 40);
        DailySummaryResult with = workday(t(9, 20), t(18, 0), new DayLeave(0.5, 0), 40);

        assertThat(without.unpaidLeaveHours()).isCloseTo(0.3333, within(DELTA));
        assertThat(without.isLate()).isTrue();
        // 8 - 7.6667 - 0.5 < 0: the 20 minutes are covered by the request
        assertThat(with.unpaidLeaveHours()).isZero();
        assertThat(with.paidLeaveHours()).isEqualTo(0.5);
        assertThat(with.isLate()).isTrue();
    }

    @Test
    @DisplayName("no approved request (a PENDING one is never passed in): missing hours are unpaid as before")
    void pendingRequest_isNotPassedIn() {
        DailySummaryResult r = workday(null, null, DayLeave.NONE, 96);

        assertThat(r.paidLeaveHours()).isZero();
        assertThat(r.unpaidLeaveHours()).isEqualTo(8.0);
    }

    @Test
    @DisplayName("weekend and holiday: leave is ignored, all zeros")
    void nonWorkingDay_ignoresLeave() {
        DailySummaryResult weekend = calculator.calculate(DayTypeEnum.WEEKEND, null, null, new DayLeave(8, 0), 40);
        DailySummaryResult holiday = calculator.calculate(DayTypeEnum.HOLIDAY, null, null, new DayLeave(8, 0), 40);

        assertThat(weekend).isEqualTo(DailySummaryResult.empty());
        assertThat(holiday).isEqualTo(DailySummaryResult.empty());
    }
}
