package com.hrmanagement.feature.statistic.summary;

import java.time.LocalDate;

import com.hrmanagement.feature.statistic.dto.RecomputeResponse;

public interface DailySummaryService {

    /**
     * Recomputes summaries for a past range. userId null = every user.
     * Rules: from not after to, to before today, at most 366 days. Unknown user: 404.
     */
    RecomputeResponse recompute(Long userId, LocalDate from, LocalDate to);

    /**
     * Job entry: computes every day after the newest summary up to today (fills days missed while
     * the app was off). With an empty table, computes only today. Safe to run twice (idempotent).
     */
    RecomputeResponse computeMissingDays();
}
