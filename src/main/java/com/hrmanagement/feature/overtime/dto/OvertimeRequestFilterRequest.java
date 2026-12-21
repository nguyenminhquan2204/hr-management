package com.hrmanagement.feature.overtime.dto;

import org.springframework.format.annotation.DateTimeFormat;

import com.hrmanagement.util.constant.OvertimeRequestStatusEnum;

import java.time.YearMonth;

/** Filters of the overtime list. All are optional. {@code month} (yyyy-MM) keeps the requests of that month. */
public record OvertimeRequestFilterRequest(
        OvertimeRequestStatusEnum status,
        Long userId,
        @DateTimeFormat(pattern = "yyyy-MM") YearMonth month
) {
}
