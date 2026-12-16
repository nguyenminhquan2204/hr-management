package com.hrmanagement.feature.statistic.summary.calc;

/**
 * Hours of approved leave requests on one working day, before the balance is applied.
 * {@code paidHours} comes from PAID requests (may be cut by the balance), {@code unpaidHours} from UNPAID ones.
 */
public record DayLeave(double paidHours, double unpaidHours) {

    public static final DayLeave NONE = new DayLeave(0, 0);

    public double totalHours() {
        return paidHours + unpaidHours;
    }
}
