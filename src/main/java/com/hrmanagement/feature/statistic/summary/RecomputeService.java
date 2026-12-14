package com.hrmanagement.feature.statistic.summary;

import java.time.LocalDate;

/**
 * Entry point for other features that change data a daily summary depends on.
 * They call this interface, never the statistic repository (ADR-005, section 8).
 */
public interface RecomputeService {

    /**
     * Recomputes one user's summary for the day, only when the day is before today.
     * Today is skipped: the end-of-day job will compute it.
     */
    void recomputeIfPast(Long userId, LocalDate date);
}
