package com.hrmanagement.feature.leave.request.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.hrmanagement.util.constant.HalfDaySessionEnum;
import com.hrmanagement.util.constant.LeaveDurationTypeEnum;
import com.hrmanagement.util.constant.LeaveTypeEnum;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Creates a leave request. Which of the other fields are needed depends on {@code durationType}
 * (FULL_DAY: dates only, HALF_DAY: one date and a session, RANGE: dates and times).
 * These rules are checked in the service (400), because bean validation cannot express them.
 * {@code toDate} may be left out: it then equals {@code fromDate}.
 */
public record CreateLeaveRequestRequest(
        @NotNull(message = "Type must not be null (PAID or UNPAID)") LeaveTypeEnum type,
        @NotNull(message = "Duration type must not be null (FULL_DAY, HALF_DAY or RANGE)")
        LeaveDurationTypeEnum durationType,
        @NotNull(message = "From date must not be null") LocalDate fromDate,
        LocalDate toDate,
        HalfDaySessionEnum halfDaySession,
        LocalTime fromTime,
        LocalTime toTime,
        @Size(max = 500, message = "Reason must be at most 500 characters") String reason
) {
}
