package com.hrmanagement.feature.statistic;

import java.time.YearMonth;

import com.hrmanagement.feature.statistic.dto.AttendanceStatisticsResponse;

/** Read side of attendance statistics (ADR-005, phase 3). */
public interface StatisticService {

    /** Statistics of the logged-in user. A null month means the current month. */
    AttendanceStatisticsResponse getMyStatistics(YearMonth month);

    /** Statistics of any user. Throws ResourceNotFoundException when the user does not exist. */
    AttendanceStatisticsResponse getUserStatistics(Long userId, YearMonth month);
}
