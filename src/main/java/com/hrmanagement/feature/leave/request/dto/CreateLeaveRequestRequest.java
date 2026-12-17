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
        @NotNull(message = "{validation.leave.type.required}") LeaveTypeEnum type,
        @NotNull(message = "{validation.leave.durationType.required}")
        LeaveDurationTypeEnum durationType,
        @NotNull(message = "{validation.fromDate.required}") LocalDate fromDate,
        LocalDate toDate,
        HalfDaySessionEnum halfDaySession,
        LocalTime fromTime,
        LocalTime toTime,
        @Size(max = 500, message = "{validation.reason.max}") String reason
) {
}
