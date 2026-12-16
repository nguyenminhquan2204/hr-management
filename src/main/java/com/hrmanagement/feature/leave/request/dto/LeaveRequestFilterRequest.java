package com.hrmanagement.feature.leave.request.dto;

import org.springframework.format.annotation.DateTimeFormat;

import com.hrmanagement.util.constant.LeaveRequestStatusEnum;

import java.time.YearMonth;

/**
 * Filters of the HR list. All are optional.
 * {@code month} (yyyy-MM) keeps the requests that touch that month, even when they start or end outside it.
 */
public record LeaveRequestFilterRequest(
        LeaveRequestStatusEnum status,
        Long userId,
        @DateTimeFormat(pattern = "yyyy-MM") YearMonth month
) {
}
