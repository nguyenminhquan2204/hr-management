package com.hrmanagement.feature.statistic.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** userId is optional: when null, every user is recomputed. */
public record RecomputeRequest(
        Long userId,
        @NotNull(message = "{validation.fromDate.required}") LocalDate from,
        @NotNull(message = "{validation.toDate.required}") LocalDate to
) {
}
