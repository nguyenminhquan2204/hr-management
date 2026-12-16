package com.hrmanagement.feature.leave.request;

import com.hrmanagement.feature.leave.calc.LeaveHoursCalculator;
import com.hrmanagement.feature.leave.calc.LeaveSpan;
import com.hrmanagement.feature.leave.calc.TimeSlot;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.config.properties.LeaveProperties;
import com.hrmanagement.exception.ConflictException;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.feature.holiday.calendar.WorkCalendar;
import com.hrmanagement.feature.leave.request.dto.CreateLeaveRequestRequest;
import com.hrmanagement.util.constant.DayTypeEnum;
import com.hrmanagement.util.constant.LeaveRequestStatusEnum;

/** Checks of a new leave request (ADR-005, phase 5). Every failure is a 400, or a 409 for an overlap. */
@Component
public class LeaveRequestValidator {

    /** Longest request, so one call cannot ask the calendar for years of days. */
    static final int MAX_DAYS = 366;

    private static final Set<LeaveRequestStatusEnum> BLOCKING_STATUSES = Set.of(
            LeaveRequestStatusEnum.PENDING, LeaveRequestStatusEnum.APPROVED);

    private final LeaveRequestRepository leaveRequestRepository;
    private final WorkCalendar workCalendar;
    private final LeaveHoursCalculator hoursCalculator;
    private final AttendanceProperties attendanceProperties;
    private final LeaveProperties leaveProperties;

    public LeaveRequestValidator(LeaveRequestRepository leaveRequestRepository, WorkCalendar workCalendar,
            LeaveHoursCalculator hoursCalculator, AttendanceProperties attendanceProperties,
            LeaveProperties leaveProperties) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.workCalendar = workCalendar;
        this.hoursCalculator = hoursCalculator;
        this.attendanceProperties = attendanceProperties;
        this.leaveProperties = leaveProperties;
    }

    /**
     * Checks the request and returns it as a clean span: fields that do not belong to the duration type
     * are dropped, and a missing {@code toDate} becomes {@code fromDate}.
     */
    public LeaveSpan validate(Long userId, CreateLeaveRequestRequest request) {
        LeaveSpan span = buildSpan(request);
        Map<LocalDate, DayTypeEnum> dayTypes = workCalendar.dayTypesBetween(span.fromDate(), span.toDate());
        if (hoursCalculator.totalHours(span, dayTypes) <= 0) {
            throw new InvalidRequestException("The request has no working hours (weekend, holiday or outside the shift)");
        }
        checkNoOverlap(userId, span, dayTypes);
        return span;
    }

    private LeaveSpan buildSpan(CreateLeaveRequestRequest request) {
        LocalDate toDate = request.toDate() != null ? request.toDate() : request.fromDate();
        if (toDate.isBefore(request.fromDate())) {
            throw new InvalidRequestException("'toDate' must not be before 'fromDate'");
        }
        if (ChronoUnit.DAYS.between(request.fromDate(), toDate) + 1 > MAX_DAYS) {
            throw new InvalidRequestException("A request must not be longer than " + MAX_DAYS + " days");
        }
        return switch (request.durationType()) {
            case FULL_DAY -> new LeaveSpan(request.type(), request.durationType(),
                    request.fromDate(), toDate, null, null, null);
            case HALF_DAY -> halfDay(request, toDate);
            case RANGE -> range(request, toDate);
        };
    }

    private LeaveSpan halfDay(CreateLeaveRequestRequest request, LocalDate toDate) {
        if (!toDate.equals(request.fromDate())) {
            throw new InvalidRequestException("A HALF_DAY request covers one day: 'toDate' must equal 'fromDate'");
        }
        if (request.halfDaySession() == null) {
            throw new InvalidRequestException("'halfDaySession' (MORNING or AFTERNOON) is required for HALF_DAY");
        }
        return new LeaveSpan(request.type(), request.durationType(), request.fromDate(), toDate,
                request.halfDaySession(), null, null);
    }

    private LeaveSpan range(CreateLeaveRequestRequest request, LocalDate toDate) {
        LocalTime from = request.fromTime();
        LocalTime to = request.toTime();
        if (from == null || to == null) {
            throw new InvalidRequestException("'fromTime' and 'toTime' are required for RANGE");
        }
        checkTime("fromTime", from);
        checkTime("toTime", to);
        if (toDate.equals(request.fromDate()) && !to.isAfter(from)) {
            throw new InvalidRequestException("'toTime' must be after 'fromTime' on the same day");
        }
        return new LeaveSpan(request.type(), request.durationType(), request.fromDate(), toDate,
                null, from, to);
    }

    // Inside the shift, and a multiple of the hour step (counted from midnight)
    private void checkTime(String name, LocalTime time) {
        if (time.isBefore(attendanceProperties.getWorkStartTime()) || time.isAfter(attendanceProperties.getWorkEndTime())) {
            throw new InvalidRequestException("'" + name + "' must be inside the shift ("
                    + attendanceProperties.getWorkStartTime() + " to " + attendanceProperties.getWorkEndTime() + ")");
        }
        double steps = time.toSecondOfDay() / 3600.0 / leaveProperties.getHourStep();
        if (Math.abs(steps - Math.round(steps)) > 1e-9) {
            throw new InvalidRequestException("'" + name + "' must be a multiple of " + leaveProperties.getHourStep() + " hour");
        }
    }

    // Two requests clash when one working day has time that both cover
    private void checkNoOverlap(Long userId, LeaveSpan span, Map<LocalDate, DayTypeEnum> dayTypes) {
        List<LeaveRequest> others = leaveRequestRepository.findByUserAndStatusesTouching(
                userId, BLOCKING_STATUSES, span.fromDate(), span.toDate());
        for (LeaveRequest other : others) {
            if (overlaps(span, other.toSpan(), dayTypes)) {
                throw new ConflictException("The request overlaps with leave request #" + other.getId());
            }
        }
    }

    private boolean overlaps(LeaveSpan a, LeaveSpan b, Map<LocalDate, DayTypeEnum> dayTypes) {
        LocalDate start = a.fromDate().isAfter(b.fromDate()) ? a.fromDate() : b.fromDate();
        LocalDate end = a.toDate().isBefore(b.toDate()) ? a.toDate() : b.toDate();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            if (dayTypes.get(day) != DayTypeEnum.WORKDAY) {
                continue; // weekends and holidays cost nothing, so they cannot clash
            }
            TimeSlot slotA = hoursCalculator.slotOn(a, day);
            TimeSlot slotB = hoursCalculator.slotOn(b, day);
            if (slotA != null && slotB != null && slotA.overlaps(slotB)) {
                return true;
            }
        }
        return false;
    }
}
