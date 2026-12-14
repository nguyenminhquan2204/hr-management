package com.hrmanagement.feature.statistic.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** userId is optional: when null, every user is recomputed. */
public record RecomputeRequest(
        Long userId,
        @NotNull(message = "From date must not be null") LocalDate from,
        @NotNull(message = "To date must not be null") LocalDate to
) {
}
