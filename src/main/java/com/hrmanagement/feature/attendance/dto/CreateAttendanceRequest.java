package com.hrmanagement.feature.attendance.dto;

import jakarta.validation.constraints.NotNull;

import com.hrmanagement.util.constant.AttendanceStatusEnum;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * If status is null, the service derives it from checkInTime:
 * none = ABSENT, after work start time = LATE, otherwise PRESENT.
 */
public record CreateAttendanceRequest(
        @NotNull(message = "{validation.userId.required}") Long userId,
        @NotNull(message = "{validation.workDate.required}") LocalDate workDate,
        LocalTime checkInTime,
        LocalTime checkOutTime,
        AttendanceStatusEnum status
) {
}
