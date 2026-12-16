package com.hrmanagement.feature.statistic.summary.calc;

import com.hrmanagement.feature.statistic.summary.AttendanceDailySummaryRepository;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.hrmanagement.feature.leave.balance.LeaveBalanceService;
import com.hrmanagement.feature.leave.calc.LeaveHoursCalculator;
import com.hrmanagement.feature.leave.calc.LeaveSpan;

/** Builds the {@link LeavePlan} of a user: the balance at the start of each year of the range. */
@Component
public class LeavePlanFactory {

    private final LeaveBalanceService leaveBalanceService;
    private final AttendanceDailySummaryRepository summaryRepository;
    private final LeaveHoursCalculator hoursCalculator;

    public LeavePlanFactory(LeaveBalanceService leaveBalanceService,
            AttendanceDailySummaryRepository summaryRepository, LeaveHoursCalculator hoursCalculator) {
        this.leaveBalanceService = leaveBalanceService;
        this.summaryRepository = summaryRepository;
        this.hoursCalculator = hoursCalculator;
    }

    /**
     * @param spans approved requests of the user that touch from..to (not empty)
     */
    public LeavePlan create(Long userId, List<LeaveSpan> spans, LocalDate from, LocalDate to) {
        Map<Integer, Double> remaining = new HashMap<>();
        for (int year = from.getYear(); year <= to.getYear(); year++) {
            LocalDate yearStart = LocalDate.of(year, 1, 1);
            LocalDate firstDay = from.isAfter(yearStart) ? from : yearStart;
            double entitled = leaveBalanceService.entitledHours(userId, year);
            // Days before the first recomputed day keep their stored numbers. The days from firstDay on
            // are recomputed, so they are NOT counted here (they may hold old values)
            double usedBefore = firstDay.isAfter(yearStart)
                    ? summaryRepository.sumPaidLeaveHours(userId, yearStart, firstDay.minusDays(1))
                    : 0;
            remaining.put(year, entitled - usedBefore);
        }
        return new LeavePlan(spans, hoursCalculator, remaining);
    }
}
