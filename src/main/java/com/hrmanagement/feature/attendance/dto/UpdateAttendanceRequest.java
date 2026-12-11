package com.hrmanagement.feature.attendance.dto;

import jakarta.validation.constraints.NotNull;

import com.hrmanagement.util.constant.AttendanceStatusEnum;

import java.time.LocalTime;

/** userId and workDate cannot be changed after creation. */
public record UpdateAttendanceRequest(
        @NotNull(message = "ID must not be null") Long id,
        LocalTime checkInTime,
        LocalTime checkOutTime,
        AttendanceStatusEnum status
) {
}
