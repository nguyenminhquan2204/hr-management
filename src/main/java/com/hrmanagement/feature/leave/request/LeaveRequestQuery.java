package com.hrmanagement.feature.leave.request;

import com.hrmanagement.feature.leave.calc.LeaveSpan;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Read-only view of approved leave for the statistic module. Owned by {@code leave}, so
 * {@code statistic} never touches the leave repository or entity (ADR-005, section 8).
 */
public interface LeaveRequestQuery {

    /**
     * APPROVED requests whose dates touch from..to, grouped by user id, oldest first.
     * A user without any such request is not in the map.
     */
    Map<Long, List<LeaveSpan>> approvedSpans(Collection<Long> userIds, LocalDate from, LocalDate to);

    /** Number of APPROVED requests the user created in [from, to). */
    long countApprovedCreatedBetween(Long userId, Instant from, Instant to);
}
