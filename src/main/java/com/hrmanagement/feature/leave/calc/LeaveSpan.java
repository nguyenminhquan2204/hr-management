package com.hrmanagement.feature.leave.calc;

import java.time.LocalDate;
import java.time.LocalTime;

import com.hrmanagement.util.constant.HalfDaySessionEnum;
import com.hrmanagement.util.constant.LeaveDurationTypeEnum;
import com.hrmanagement.util.constant.LeaveTypeEnum;

/**
 * The part of a leave request that decides which hours it covers. A plain value (no JPA), so the
 * calculators and the statistic module can use it without touching the entity.
 * {@code halfDaySession} is set only for HALF_DAY, {@code fromTime} and {@code toTime} only for RANGE.
 */
public record LeaveSpan(
        LeaveTypeEnum type,
        LeaveDurationTypeEnum durationType,
        LocalDate fromDate,
        LocalDate toDate,
        HalfDaySessionEnum halfDaySession,
        LocalTime fromTime,
        LocalTime toTime) {
}
