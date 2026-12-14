package com.hrmanagement.feature.statistic.dto;

/** Counts of one compute run. A failed user is logged and skipped, it does not stop the run. */
public record RecomputeResponse(int processedUsers, int failedUsers, int summaries) {

    public static RecomputeResponse empty() {
        return new RecomputeResponse(0, 0, 0);
    }

    public RecomputeResponse plus(RecomputeResponse other) {
        return new RecomputeResponse(
                processedUsers + other.processedUsers,
                failedUsers + other.failedUsers,
                summaries + other.summaries);
    }
}
