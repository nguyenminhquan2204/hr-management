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

    /**
     * Recomputes one user's summaries from {@code from} to {@code to}, in date order. The end is cut to
     * yesterday (today is left to the end-of-day job). Does nothing when the cut range is empty.
     * Used when a change reaches many days, such as a new leave ledger line (ADR-005, 6.3).
     */
    void recomputePast(Long userId, LocalDate from, LocalDate to);
}
