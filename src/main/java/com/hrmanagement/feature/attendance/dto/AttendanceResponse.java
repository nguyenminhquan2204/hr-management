package com.hrmanagement.feature.attendance.dto;

import com.hrmanagement.feature.attendance.Attendance;
import com.hrmanagement.util.constant.AttendanceStatusEnum;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record AttendanceResponse(
        Long id,
        Long userId,
        String userName,
        LocalDate workDate,
        LocalTime checkInTime,
        LocalTime checkOutTime,
        AttendanceStatusEnum status,
        Instant createdAt,
        Instant updatedAt
) {
    public static AttendanceResponse fromEntity(Attendance attendance) {
        return new AttendanceResponse(
                attendance.getId(),
                attendance.getUser().getId(),
                attendance.getUser().getName(),
                attendance.getWorkDate(),
                attendance.getCheckInTime(),
                attendance.getCheckOutTime(),
                attendance.getStatus(),
                attendance.getCreatedAt(),
                attendance.getUpdatedAt()
        );
    }
}
