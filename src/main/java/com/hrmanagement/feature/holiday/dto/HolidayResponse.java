package com.hrmanagement.feature.holiday.dto;

import com.hrmanagement.feature.holiday.Holiday;

import java.time.Instant;
import java.time.LocalDate;

public record HolidayResponse(
        Long id,
        LocalDate holidayDate,
        String name,
        Instant createdAt,
        Instant updatedAt
) {
    public static HolidayResponse fromEntity(Holiday holiday) {
        return new HolidayResponse(
                holiday.getId(),
                holiday.getHolidayDate(),
                holiday.getName(),
                holiday.getCreatedAt(),
                holiday.getUpdatedAt()
        );
    }
}
