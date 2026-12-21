package com.hrmanagement.feature.statistic.summary.job;

import com.hrmanagement.feature.statistic.summary.DailySummaryServiceImpl;
import com.hrmanagement.feature.statistic.summary.AttendanceDailySummaryRepository;
import com.hrmanagement.feature.statistic.summary.AttendanceDailySummary;

import com.hrmanagement.feature.statistic.summary.calc.DailySummaryCalculator;
import com.hrmanagement.feature.statistic.summary.calc.DailySummaryResult;
import com.hrmanagement.feature.statistic.summary.calc.DayLeave;
import com.hrmanagement.feature.statistic.summary.calc.LeavePlan;
import com.hrmanagement.feature.statistic.summary.calc.LeavePlanFactory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.feature.attendance.Attendance;
import com.hrmanagement.feature.attendance.AttendanceRepository;
import com.hrmanagement.feature.leave.request.LeaveRequestQuery;
import com.hrmanagement.feature.leave.calc.LeaveSpan;
import com.hrmanagement.feature.overtime.OvertimeRequestQuery;
import com.hrmanagement.feature.statistic.dto.RecomputeResponse;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Computes and saves summaries for a batch of users in ONE transaction.
 * Separate bean so the @Transactional proxy works when DailySummaryServiceImpl calls it.
 */
@Component
public class DailySummaryBatchProcessor {

    private static final Logger log = LoggerFactory.getLogger(DailySummaryBatchProcessor.class);

    private record UserDay(Long userId, LocalDate date) {
    }

    private final AttendanceRepository attendanceRepository;
    private final AttendanceDailySummaryRepository summaryRepository;
    private final DailySummaryCalculator calculator;
    private final LeaveRequestQuery leaveRequestQuery;
    private final OvertimeRequestQuery overtimeRequestQuery;
    private final LeavePlanFactory leavePlanFactory;
    private final Clock clock;

    public DailySummaryBatchProcessor(AttendanceRepository attendanceRepository,
            AttendanceDailySummaryRepository summaryRepository,
            DailySummaryCalculator calculator,
            LeaveRequestQuery leaveRequestQuery,
            OvertimeRequestQuery overtimeRequestQuery,
            LeavePlanFactory leavePlanFactory,
            Clock clock) {
        this.attendanceRepository = attendanceRepository;
        this.summaryRepository = summaryRepository;
        this.calculator = calculator;
        this.leaveRequestQuery = leaveRequestQuery;
        this.overtimeRequestQuery = overtimeRequestQuery;
        this.leavePlanFactory = leavePlanFactory;
        this.clock = clock;
    }

    /**
     * Upserts one summary per user per day in from..to. A user whose calculation throws is logged
     * and skipped. A database error is thrown to the caller, which retries user by user.
     */
    @Transactional
    public RecomputeResponse process(List<User> users, LocalDate from, LocalDate to,
            Map<LocalDate, DayTypeEnum> dayTypes) {
        List<Long> userIds = users.stream().map(User::getId).toList();
        Map<UserDay, Attendance> attendances = index(
                attendanceRepository.findByUserIdInAndWorkDateBetween(userIds, from, to),
                a -> new UserDay(a.getUser().getId(), a.getWorkDate()));
        Map<UserDay, AttendanceDailySummary> existing = index(
                summaryRepository.findByUserIdInAndWorkDateBetween(userIds, from, to),
                s -> new UserDay(s.getUser().getId(), s.getWorkDate()));

        // One query for the approved leave of the whole batch. Most users have none
        Map<Long, List<LeaveSpan>> leaveByUser = leaveRequestQuery.approvedSpans(userIds, from, to);
        // And one for the approved overtime of the batch
        Map<Long, Map<LocalDate, Double>> overtimeByUser = overtimeRequestQuery.approvedHoursByDay(userIds, from, to);

        Instant now = Instant.now(clock);
        List<AttendanceDailySummary> toSave = new ArrayList<>();
        int failed = 0;
        for (User user : users) {
            try {
                toSave.addAll(buildForUser(user, from, to, dayTypes, attendances, existing,
                        leaveByUser.get(user.getId()), overtimeByUser.getOrDefault(user.getId(), Map.of()), now));
            } catch (RuntimeException e) {
                failed++;
                // Only ids are logged: no personal data
                log.error("Daily summary failed for userId={}", user.getId(), e);
            }
        }
        summaryRepository.saveAll(toSave);
        return new RecomputeResponse(users.size() - failed, failed, toSave.size());
    }

    private List<AttendanceDailySummary> buildForUser(User user, LocalDate from, LocalDate to,
            Map<LocalDate, DayTypeEnum> dayTypes, Map<UserDay, Attendance> attendances,
            Map<UserDay, AttendanceDailySummary> existing, List<LeaveSpan> leaveSpans,
            Map<LocalDate, Double> overtimeByDay, Instant now) {
        List<AttendanceDailySummary> result = new ArrayList<>();
        // No summary for days before the account existed
        LocalDate firstDay = firstEligibleDay(user, from);
        // The balance is spent day by day in date order, so the plan starts at the first day we write
        LeavePlan leavePlan = leaveSpans == null || firstDay.isAfter(to)
                ? null
                : leavePlanFactory.create(user.getId(), leaveSpans, firstDay, to);
        for (LocalDate day = firstDay; !day.isAfter(to); day = day.plusDays(1)) {
            UserDay key = new UserDay(user.getId(), day);
            Attendance attendance = attendances.get(key);
            DayTypeEnum dayType = dayTypes.get(day);

            DailySummaryResult numbers = calculateDay(dayType, day, attendance, leavePlan,
                    overtimeByDay.getOrDefault(day, 0.0));

            AttendanceDailySummary summary = existing.get(key);
            if (summary == null) {
                summary = new AttendanceDailySummary();
                summary.setUser(user);
                summary.setWorkDate(day);
            }
            summary.apply(dayType, numbers, now);
            result.add(summary);
        }
        return result;
    }

    private DailySummaryResult calculateDay(DayTypeEnum dayType, LocalDate day, Attendance attendance,
            LeavePlan leavePlan, double overtimeHours) {
        var checkIn = attendance == null ? null : attendance.getCheckInTime();
        var checkOut = attendance == null ? null : attendance.getCheckOutTime();
        if (leavePlan == null || dayType != DayTypeEnum.WORKDAY) {
            return calculator.calculate(dayType, checkIn, checkOut, DayLeave.NONE, 0, overtimeHours);
        }
        DailySummaryResult result = calculator.calculate(dayType, checkIn, checkOut,
                leavePlan.requestedOn(day), leavePlan.remainingOn(day), overtimeHours);
        leavePlan.consume(day, result.paidLeaveHours());
        return result;
    }

    private LocalDate firstEligibleDay(User user, LocalDate from) {
        if (user.getCreatedAt() == null) {
            return from; // old rows without audit data
        }
        LocalDate createdDate = LocalDate.ofInstant(user.getCreatedAt(), clock.getZone());
        return createdDate.isAfter(from) ? createdDate : from;
    }

    private <T, K> Map<K, T> index(List<T> items, Function<T, K> keyOf) {
        Map<K, T> map = new HashMap<>();
        items.forEach(item -> map.put(keyOf.apply(item), item));
        return map;
    }
}
