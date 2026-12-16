package com.hrmanagement.feature.statistic.summary;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.feature.leave.balance.LeaveUsageProvider;

import java.time.LocalDate;

/** Reads the leave already used from the daily summaries (ADR-005, 3.7). */
@Component
public class SummaryLeaveUsageProvider implements LeaveUsageProvider {

    private final AttendanceDailySummaryRepository summaryRepository;

    public SummaryLeaveUsageProvider(AttendanceDailySummaryRepository summaryRepository) {
        this.summaryRepository = summaryRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public double paidLeaveHours(Long userId, int year) {
        return summaryRepository.sumPaidLeaveHours(userId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }
}
