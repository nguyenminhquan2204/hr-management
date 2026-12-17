package com.hrmanagement.feature.statistic;

import com.hrmanagement.feature.leave.balance.LeaveBalanceService;
import com.hrmanagement.feature.leave.request.LeaveRequestQuery;
import com.hrmanagement.feature.statistic.summary.AttendanceDailySummaryRepository;
import com.hrmanagement.feature.statistic.summary.calc.MonthlyTotals;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.LocalizedMessage;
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
    private final LeaveRequestQuery leaveRequestQuery;
    private final Clock clock;

    public StatisticServiceImpl(AttendanceDailySummaryRepository summaryRepository,
            UserRepository userRepository, LeaveBalanceService leaveBalanceService,
            LeaveRequestQuery leaveRequestQuery, Clock clock) {
        this.summaryRepository = summaryRepository;
        this.userRepository = userRepository;
        this.leaveBalanceService = leaveBalanceService;
        this.leaveRequestQuery = leaveRequestQuery;
        this.clock = clock;
    }

    @Override
    public AttendanceStatisticsResponse getMyStatistics(YearMonth month) {
        // The id comes from the JWT only, never from the client
        Long userId = SecurityUtil.getCurrentUserId()
                .orElseThrow(() -> new InvalidRequestException(LocalizedMessage.of("error.auth.userId.missing")));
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

        // Remaining leave is per YEAR, the other fields are per month. Overtime stays null until phase 6
        double remainingLeaveHours = leaveBalanceService.getBalance(userId, target.getYear()).remainingHours();
        // Requests are counted by the month they were CREATED in, not the month of the leave
        int leaveRequestCount = (int) leaveRequestQuery.countApprovedCreatedBetween(userId,
                target.atDay(1).atStartOfDay(clock.getZone()).toInstant(),
                target.plusMonths(1).atDay(1).atStartOfDay(clock.getZone()).toInstant());
        return new AttendanceStatisticsResponse(
                userId,
                target.toString(),
                target.getYear(),
                totals.asOfDate(),
                totals.workedHours(),
                null,
                totals.paidLeaveHours(),
                totals.unpaidLeaveHours(),
                remainingLeaveHours,
                leaveRequestCount,
                totals.lateCount(),
                totals.earlyLeaveCount(),
                totals.incompleteDays());
    }
}
