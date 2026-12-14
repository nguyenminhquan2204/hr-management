package com.hrmanagement.feature.holiday.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateHolidayRequest(
        @NotNull(message = "ID must not be null") Long id,
        @NotNull(message = "Holiday date must not be null") LocalDate holidayDate,
        @NotBlank(message = "Holiday name must not be blank")
        @Size(max = 255, message = "Holiday name must be at most 255 characters") String name
) {
}
