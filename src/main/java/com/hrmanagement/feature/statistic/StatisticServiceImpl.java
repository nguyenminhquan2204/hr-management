package com.hrmanagement.feature.statistic;

import com.hrmanagement.feature.statistic.summary.AttendanceDailySummaryRepository;
import com.hrmanagement.feature.statistic.summary.MonthlyTotals;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.statistic.dto.AttendanceStatisticsResponse;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.security.SecurityUtil;

import java.time.Clock;
import java.time.YearMonth;

@Service
@Transactional(readOnly = true)
public class StatisticServiceImpl implements StatisticService {

    private final AttendanceDailySummaryRepository summaryRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public StatisticServiceImpl(AttendanceDailySummaryRepository summaryRepository,
            UserRepository userRepository, Clock clock) {
        this.summaryRepository = summaryRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    public AttendanceStatisticsResponse getMyStatistics(YearMonth month) {
        // The id comes from the JWT only, never from the client
        Long userId = SecurityUtil.getCurrentUserId()
                .orElseThrow(() -> new InvalidRequestException("Current user id is not available in the token"));
        return getUserStatistics(userId, month);
    }

    @Override
    public AttendanceStatisticsResponse getUserStatistics(Long userId, YearMonth month) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User", "id", userId);
        }
        YearMonth target = month != null ? month : YearMonth.now(clock);
        MonthlyTotals totals = summaryRepository.sumByUserAndRange(
                userId, target.atDay(1), target.atEndOfMonth());

        // Overtime, paid leave, remaining leave and request count stay null until phases 4 to 6
        return new AttendanceStatisticsResponse(
                userId,
                target.toString(),
                target.getYear(),
                totals.asOfDate(),
                totals.workedHours(),
                null,
                null,
                totals.unpaidLeaveHours(),
                null,
                null,
                totals.lateCount(),
                totals.earlyLeaveCount(),
                totals.incompleteDays());
    }
}
