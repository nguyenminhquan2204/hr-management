package com.hrmanagement.feature.statistic;

import com.hrmanagement.feature.leave.LeaveBalanceService;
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
    private final LeaveBalanceService leaveBalanceService;
    private final Clock clock;

    public StatisticServiceImpl(AttendanceDailySummaryRepository summaryRepository,
            UserRepository userRepository, LeaveBalanceService leaveBalanceService, Clock clock) {
        this.summaryRepository = summaryRepository;
        this.userRepository = userRepository;
        this.leaveBalanceService = leaveBalanceService;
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

        // Remaining leave is per YEAR, the other fields are per month. Overtime, paid leave and the
        // request count stay null until phases 5 and 6
        double remainingLeaveHours = leaveBalanceService.getBalance(userId, target.getYear()).remainingHours();
        return new AttendanceStatisticsResponse(
                userId,
                target.toString(),
                target.getYear(),
                totals.asOfDate(),
                totals.workedHours(),
                null,
                null,
                totals.unpaidLeaveHours(),
                remainingLeaveHours,
                null,
                totals.lateCount(),
                totals.earlyLeaveCount(),
                totals.incompleteDays());
    }
}
