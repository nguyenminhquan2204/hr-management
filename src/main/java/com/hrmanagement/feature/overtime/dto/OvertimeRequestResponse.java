package com.hrmanagement.feature.overtime.dto;

import com.hrmanagement.feature.overtime.OvertimeRequest;
import com.hrmanagement.util.constant.OvertimeRequestStatusEnum;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record OvertimeRequestResponse(
        Long id,
        Long userId,
        LocalDate workDate,
        LocalTime startTime,
        LocalTime endTime,
        double hours,
        OvertimeRequestStatusEnum status,
        String reason,
        Long decidedBy,
        Instant decidedAt,
        Instant createdAt
) {
    public static OvertimeRequestResponse fromEntity(OvertimeRequest request) {
        return new OvertimeRequestResponse(
                request.getId(),
                request.getUser().getId(),
                request.getWorkDate(),
                request.getStartTime(),
                request.getEndTime(),
                request.hours(),
                request.getStatus(),
                request.getReason(),
                request.getDecidedBy(),
                request.getDecidedAt(),
                request.getCreatedAt()
        );
    }
}
