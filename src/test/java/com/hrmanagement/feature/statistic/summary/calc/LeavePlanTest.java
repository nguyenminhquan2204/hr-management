package com.hrmanagement.feature.statistic.summary.calc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.feature.leave.calc.LeaveHoursCalculator;
import com.hrmanagement.feature.leave.calc.LeaveSpan;
import com.hrmanagement.util.constant.DayTypeEnum;
import com.hrmanagement.util.constant.LeaveDurationTypeEnum;
import com.hrmanagement.util.constant.LeaveTypeEnum;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The balance is spent oldest day first (ADR-005, 3.5). */
class LeavePlanTest {

    private final AttendanceProperties properties = new AttendanceProperties();
    private final LeaveHoursCalculator hoursCalculator = new LeaveHoursCalculator(properties);
    private final DailySummaryCalculator dayCalculator = new DailySummaryCalculator(properties);

    private LeaveSpan full(LeaveTypeEnum type, LocalDate from, LocalDate to) {
        return new LeaveSpan(type, LeaveDurationTypeEnum.FULL_DAY, from, to, null, null, null);
    }

    @Test
    @DisplayName("a 3-day PAID request with 12 hours of balance: 8 paid, 4 paid + 4 unpaid, then 8 unpaid")
    void balanceRunsOutInTheMiddle() {
        LocalDate mon = LocalDate.of(2026, 12, 14);
        LeavePlan plan = new LeavePlan(List.of(full(LeaveTypeEnum.PAID, mon, mon.plusDays(2))),
                hoursCalculator, Map.of(2026, 20.0));
        double[] paid = new double[3];
        double[] unpaid = new double[3];

        for (int i = 0; i < 3; i++) {
            LocalDate day = mon.plusDays(i);
            DailySummaryResult r = dayCalculator.calculate(DayTypeEnum.WORKDAY, null, null,
                    plan.requestedOn(day), plan.remainingOn(day));
            plan.consume(day, r.paidLeaveHours());
            paid[i] = r.paidLeaveHours();
            unpaid[i] = r.unpaidLeaveHours();
        }

        assertThat(paid).containsExactly(8.0, 8.0, 4.0);
        assertThat(unpaid).containsExactly(0.0, 0.0, 4.0);
    }

    @Test
    @DisplayName("the balance of a new year starts fresh: nothing is carried over")
    void newYear_ownBalance() {
        LocalDate dec31 = LocalDate.of(2026, 12, 31);
        LocalDate jan4 = LocalDate.of(2027, 1, 4);
        LeavePlan plan = new LeavePlan(List.of(full(LeaveTypeEnum.PAID, dec31, jan4)),
                hoursCalculator, Map.of(2026, 5.0, 2027, 96.0));

        assertThat(plan.remainingOn(dec31)).isEqualTo(5.0);
        assertThat(plan.remainingOn(jan4)).isEqualTo(96.0);
        plan.consume(dec31, 5.0);
        assertThat(plan.remainingOn(dec31)).isZero();
        assertThat(plan.remainingOn(jan4)).isEqualTo(96.0);
    }

    @Test
    @DisplayName("two requests on the same day add up, split by type")
    void requestedOn_addsByType() {
        LocalDate day = LocalDate.of(2026, 12, 14);
        LeaveSpan paidMorning = new LeaveSpan(LeaveTypeEnum.PAID, LeaveDurationTypeEnum.HALF_DAY, day, day,
                com.hrmanagement.util.constant.HalfDaySessionEnum.MORNING, null, null);
        LeaveSpan unpaidAfternoon = new LeaveSpan(LeaveTypeEnum.UNPAID, LeaveDurationTypeEnum.HALF_DAY, day, day,
                com.hrmanagement.util.constant.HalfDaySessionEnum.AFTERNOON, null, null);
        LeavePlan plan = new LeavePlan(List.of(paidMorning, unpaidAfternoon), hoursCalculator, Map.of(2026, 96.0));

        DayLeave requested = plan.requestedOn(day);

        assertThat(requested.paidHours()).isEqualTo(4.0);
        assertThat(requested.unpaidHours()).isEqualTo(4.0);
        assertThat(plan.requestedOn(day.plusDays(1))).isEqualTo(DayLeave.NONE);
    }
}
