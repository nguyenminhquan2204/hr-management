package com.hrmanagement.config.properties;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

/**
 * Attendance rules. Bound from app.attendance.* in application.yml.
 * Validated at startup: an invalid shift config stops the app (ADR-005, phase 0).
 */
@Component
@ConfigurationProperties(prefix = "app.attendance")
public class AttendanceProperties implements InitializingBean {

    /** Shift start. Check-in after this time is late. */
    private LocalTime workStartTime = LocalTime.of(9, 0);

    /** Shift end. Check-out before this time is an early leave. */
    private LocalTime workEndTime = LocalTime.of(18, 0);

    /** Break inside the shift (not counted as worked time). */
    private LocalTime breakStartTime = LocalTime.of(12, 0);
    private LocalTime breakEndTime = LocalTime.of(13, 0);

    /** Days employees must work. Others are weekend days. */
    private Set<DayOfWeek> workingDays = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);

    /** Spring cron (6 fields) for the end-of-day summary job. */
    private String summaryCron = "0 55 23 * * *";

    /** Shared secret for check-in / check-out (X-API-Key header). Empty = endpoints disabled. */
    private String apiKey = "";

    /** Fails fast when the shift config is wrong. Runs once after binding. */
    @Override
    public void afterPropertiesSet() {
        validate();
    }

    /** Throws IllegalStateException with a clear message when the config is invalid. */
    public void validate() {
        if (workStartTime == null || workEndTime == null || breakStartTime == null || breakEndTime == null) {
            throw new IllegalStateException("app.attendance: work and break times must not be empty");
        }
        boolean isOrdered = workStartTime.isBefore(breakStartTime)
                && breakStartTime.isBefore(breakEndTime)
                && breakEndTime.isBefore(workEndTime);
        if (!isOrdered) {
            throw new IllegalStateException(
                    "app.attendance: times must satisfy work-start < break-start < break-end < work-end");
        }
        if (workingDays == null || workingDays.isEmpty()) {
            throw new IllegalStateException("app.attendance.working-days must not be empty");
        }
        if (summaryCron == null || !CronExpression.isValidExpression(summaryCron)) {
            throw new IllegalStateException("app.attendance.summary-cron is not a valid cron expression");
        }
    }

    /** Standard working hours per day: (end - start) - break. Default 8.0. */
    public double standardHours() {
        long shift = Duration.between(workStartTime, workEndTime).toMinutes();
        long breakMinutes = Duration.between(breakStartTime, breakEndTime).toMinutes();
        return (shift - breakMinutes) / 60.0;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public LocalTime getWorkStartTime() {
        return workStartTime;
    }

    public void setWorkStartTime(LocalTime workStartTime) {
        this.workStartTime = workStartTime;
    }

    public LocalTime getWorkEndTime() {
        return workEndTime;
    }

    public void setWorkEndTime(LocalTime workEndTime) {
        this.workEndTime = workEndTime;
    }

    public LocalTime getBreakStartTime() {
        return breakStartTime;
    }

    public void setBreakStartTime(LocalTime breakStartTime) {
        this.breakStartTime = breakStartTime;
    }

    public LocalTime getBreakEndTime() {
        return breakEndTime;
    }

    public void setBreakEndTime(LocalTime breakEndTime) {
        this.breakEndTime = breakEndTime;
    }

    public Set<DayOfWeek> getWorkingDays() {
        return workingDays;
    }

    public void setWorkingDays(Set<DayOfWeek> workingDays) {
        this.workingDays = workingDays;
    }

    public String getSummaryCron() {
        return summaryCron;
    }

    public void setSummaryCron(String summaryCron) {
        this.summaryCron = summaryCron;
    }
}
