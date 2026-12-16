package com.hrmanagement.feature.statistic.summary;

import com.hrmanagement.feature.statistic.summary.calc.DailySummaryResult;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.hrmanagement.feature.user.User;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Result of the end-of-day job: one row per user per day (ADR-005, 5.5).
 * Derived data, so it does NOT extend BaseEntity: no audit columns, no soft delete.
 * It is overwritten (upsert) every time the day is recomputed.
 */
@Entity
@Table(name = "attendance_daily_summaries",
        uniqueConstraints = @UniqueConstraint(name = "uk_daily_summary_user_date",
                columnNames = { "user_id", "work_date" }))
public class AttendanceDailySummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_type", nullable = false, length = 20)
    private DayTypeEnum dayType;

    @Column(name = "worked_hours", nullable = false)
    private double workedHours;

    @Column(name = "overtime_hours", nullable = false)
    private double overtimeHours;

    @Column(name = "paid_leave_hours", nullable = false)
    private double paidLeaveHours;

    @Column(name = "unpaid_leave_hours", nullable = false)
    private double unpaidLeaveHours;

    @Column(name = "is_late", nullable = false)
    private boolean late;

    @Column(name = "is_early_leave", nullable = false)
    private boolean earlyLeave;

    @Column(name = "is_incomplete", nullable = false)
    private boolean incomplete;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;

    public AttendanceDailySummary() {
    }

    /** Overwrites every computed value. Used for both insert and re-compute. */
    public void apply(DayTypeEnum dayType, DailySummaryResult result, Instant computedAt) {
        this.dayType = dayType;
        this.workedHours = result.workedHours();
        this.overtimeHours = result.overtimeHours();
        this.paidLeaveHours = result.paidLeaveHours();
        this.unpaidLeaveHours = result.unpaidLeaveHours();
        this.late = result.isLate();
        this.earlyLeave = result.isEarlyLeave();
        this.incomplete = result.isIncomplete();
        this.computedAt = computedAt;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public DayTypeEnum getDayType() {
        return dayType;
    }

    public double getWorkedHours() {
        return workedHours;
    }

    public double getOvertimeHours() {
        return overtimeHours;
    }

    public double getPaidLeaveHours() {
        return paidLeaveHours;
    }

    public double getUnpaidLeaveHours() {
        return unpaidLeaveHours;
    }

    public boolean isLate() {
        return late;
    }

    public boolean isEarlyLeave() {
        return earlyLeave;
    }

    public boolean isIncomplete() {
        return incomplete;
    }

    public Instant getComputedAt() {
        return computedAt;
    }
}
