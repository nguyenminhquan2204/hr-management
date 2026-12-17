package com.hrmanagement.feature.holiday.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateHolidayRequest(
        @NotNull(message = "{validation.holiday.date.required}") LocalDate holidayDate,
        @NotBlank(message = "{validation.holiday.name.required}")
        @Size(max = 255, message = "{validation.holiday.name.max}") String name
) {
}
