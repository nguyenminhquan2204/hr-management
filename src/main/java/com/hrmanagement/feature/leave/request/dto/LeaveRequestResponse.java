package com.hrmanagement.feature.leave.request.dto;

import com.hrmanagement.feature.leave.request.LeaveRequest;
import com.hrmanagement.util.constant.HalfDaySessionEnum;
import com.hrmanagement.util.constant.LeaveDurationTypeEnum;
import com.hrmanagement.util.constant.LeaveRequestStatusEnum;
import com.hrmanagement.util.constant.LeaveTypeEnum;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record LeaveRequestResponse(
        Long id,
        Long userId,
        LeaveTypeEnum type,
        LeaveDurationTypeEnum durationType,
        LocalDate fromDate,
        LocalDate toDate,
        HalfDaySessionEnum halfDaySession,
        LocalTime fromTime,
        LocalTime toTime,
        LeaveRequestStatusEnum status,
        String reason,
        Long decidedBy,
        Instant decidedAt,
        Instant createdAt
) {
    public static LeaveRequestResponse fromEntity(LeaveRequest request) {
        return new LeaveRequestResponse(
                request.getId(),
                request.getUser().getId(),
                request.getType(),
                request.getDurationType(),
                request.getFromDate(),
                request.getToDate(),
                request.getHalfDaySession(),
                request.getFromTime(),
                request.getToTime(),
                request.getStatus(),
                request.getReason(),
                request.getDecidedBy(),
                request.getDecidedAt(),
                request.getCreatedAt()
        );
    }
}
