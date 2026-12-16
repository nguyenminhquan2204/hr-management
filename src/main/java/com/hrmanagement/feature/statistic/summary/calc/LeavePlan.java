package com.hrmanagement.feature.statistic.summary.calc;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.hrmanagement.feature.leave.calc.LeaveHoursCalculator;
import com.hrmanagement.feature.leave.calc.LeaveSpan;
import com.hrmanagement.util.constant.LeaveTypeEnum;

/**
 * Leave of ONE user over a range of days being recomputed. Not a Spring bean: one instance per user per run.
 * Holds the approved requests and the paid leave balance left at the start of each year in the range.
 * The caller walks the days in date order and calls {@link #consume} after each day, so the balance
 * is spent oldest day first (ADR-005, 3.5).
 */
public class LeavePlan {

    private final List<LeaveSpan> spans;
    private final LeaveHoursCalculator hoursCalculator;
    private final Map<Integer, Double> remainingByYear;

    /**
     * @param remainingByYear for each year of the range: granted + adjusted minus the paid leave of the
     *                        days of that year that come BEFORE the first recomputed day
     */
    public LeavePlan(List<LeaveSpan> spans, LeaveHoursCalculator hoursCalculator,
            Map<Integer, Double> remainingByYear) {
        this.spans = spans;
        this.hoursCalculator = hoursCalculator;
        this.remainingByYear = new HashMap<>(remainingByYear);
    }

    /** Hours the approved requests ask for on a day. Call it for working days only. */
    public DayLeave requestedOn(LocalDate day) {
        double paid = 0;
        double unpaid = 0;
        for (LeaveSpan span : spans) {
            double hours = hoursCalculator.hoursOn(span, day);
            if (span.type() == LeaveTypeEnum.PAID) {
                paid += hours;
            } else {
                unpaid += hours;
            }
        }
        return new DayLeave(paid, unpaid);
    }

    /** Paid leave still available in the year of the day. Never negative. */
    public double remainingOn(LocalDate day) {
        return Math.max(0, remainingByYear.getOrDefault(day.getYear(), 0.0));
    }

    /** Takes hours from the balance of the year of the day. */
    public void consume(LocalDate day, double paidHours) {
        remainingByYear.merge(day.getYear(), -paidHours, Double::sum);
    }
}
