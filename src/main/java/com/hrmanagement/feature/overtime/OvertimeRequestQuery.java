package com.hrmanagement.feature.overtime;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;

/**
 * Read-only view of approved overtime for the statistic module. Owned by {@code overtime}, so
 * {@code statistic} never touches the overtime repository or entity (ADR-005, section 8).
 */
public interface OvertimeRequestQuery {

    /**
     * Hours of APPROVED requests from..to (both ends included), grouped by user id and then by day.
     * Several requests on one day are added up. A user without any such request is not in the map.
     */
    Map<Long, Map<LocalDate, Double>> approvedHoursByDay(Collection<Long> userIds, LocalDate from, LocalDate to);
}
