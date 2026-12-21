package com.hrmanagement.feature.statistic.summary.calc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Rule 3.4 of ADR-005: overtime comes from approved requests only. Standard day S = 8 hours. */
class DailySummaryCalculatorOvertimeTest {

    private final DailySummaryCalculator calculator = new DailySummaryCalculator(new AttendanceProperties());

    @Test
    @DisplayName("workday: overtime is added and the rest of the day is unchanged")
    void workday_overtimeAdded() {
        DailySummaryResult r = calculator.calculate(DayTypeEnum.WORKDAY, LocalTime.of(9, 0), LocalTime.of(18, 0),
                DayLeave.NONE, 0, 2.5);

        assertThat(r.overtimeHours()).isEqualTo(2.5);
        assertThat(r.workedHours()).isEqualTo(8.0);
        assertThat(r.unpaidLeaveHours()).isZero();
    }

    @Test
    @DisplayName("overtime does not cover a missing hour of the same day (late stays unpaid)")
    void workday_overtimeDoesNotCoverShortage() {
        DailySummaryResult r = calculator.calculate(DayTypeEnum.WORKDAY, LocalTime.of(10, 0), LocalTime.of(18, 0),
                DayLeave.NONE, 0, 3);

        assertThat(r.overtimeHours()).isEqualTo(3.0);
        assertThat(r.unpaidLeaveHours()).isEqualTo(1.0);
        assertThat(r.isLate()).isTrue();
    }

    @Test
    @DisplayName("weekend and holiday: overtime is kept, every other number is 0")
    void dayOff_onlyOvertime() {
        for (DayTypeEnum type : new DayTypeEnum[] { DayTypeEnum.WEEKEND, DayTypeEnum.HOLIDAY }) {
            DailySummaryResult r = calculator.calculate(type, LocalTime.of(9, 0), LocalTime.of(12, 0),
                    DayLeave.NONE, 0, 4);

            assertThat(r.overtimeHours()).isEqualTo(4.0);
            assertThat(r.workedHours()).isZero();
            assertThat(r.unpaidLeaveHours()).isZero();
            assertThat(r.isLate()).isFalse();
        }
    }

    @Test
    @DisplayName("no overtime passed: the older overloads still give 0")
    void noOvertime_isZero() {
        DailySummaryResult r = calculator.calculate(DayTypeEnum.WORKDAY, LocalTime.of(9, 0), LocalTime.of(18, 0));

        assertThat(r.overtimeHours()).isZero();
        assertThat(calculator.calculate(DayTypeEnum.WEEKEND, null, null)).isEqualTo(DailySummaryResult.empty());
    }
}
