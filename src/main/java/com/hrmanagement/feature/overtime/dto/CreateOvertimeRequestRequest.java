package com.hrmanagement.feature.overtime.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Creates an overtime request for one day. The times are checked in the service (400):
 * {@code endTime} after {@code startTime}, a multiple of the hour step, and after the end of the shift
 * on a working day. A weekend or a holiday accepts any time of the day.
 */
public record CreateOvertimeRequestRequest(
        @NotNull(message = "{validation.workDate.required}") LocalDate workDate,
        @NotNull(message = "{validation.startTime.required}") LocalTime startTime,
        @NotNull(message = "{validation.endTime.required}") LocalTime endTime,
        @Size(max = 500, message = "{validation.reason.max}") String reason
) {
}
