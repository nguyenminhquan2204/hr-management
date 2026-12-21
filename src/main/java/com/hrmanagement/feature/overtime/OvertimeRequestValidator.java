package com.hrmanagement.feature.overtime;

import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.config.properties.LeaveProperties;
import com.hrmanagement.exception.ConflictException;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.LocalizedMessage;
import com.hrmanagement.feature.holiday.calendar.WorkCalendar;
import com.hrmanagement.feature.overtime.dto.CreateOvertimeRequestRequest;
import com.hrmanagement.util.constant.OvertimeRequestStatusEnum;

/**
 * Checks of a new overtime request (ADR-005, 3.4 and phase 6). Every failure is a 400, or a 409 for an overlap.
 * Past days are allowed (answer N6): the request must be approved, then the day is recomputed.
 */
@Component
public class OvertimeRequestValidator {

    private static final Set<OvertimeRequestStatusEnum> BLOCKING_STATUSES = Set.of(
            OvertimeRequestStatusEnum.PENDING, OvertimeRequestStatusEnum.APPROVED);

    private static final double SECONDS_PER_HOUR = 3600.0;

    private final OvertimeRequestRepository overtimeRequestRepository;
    private final WorkCalendar workCalendar;
    private final AttendanceProperties attendanceProperties;
    private final LeaveProperties leaveProperties;

    public OvertimeRequestValidator(OvertimeRequestRepository overtimeRequestRepository,
            WorkCalendar workCalendar, AttendanceProperties attendanceProperties,
            LeaveProperties leaveProperties) {
        this.overtimeRequestRepository = overtimeRequestRepository;
        this.workCalendar = workCalendar;
        this.attendanceProperties = attendanceProperties;
        this.leaveProperties = leaveProperties;
    }

    public void validate(Long userId, CreateOvertimeRequestRequest request) {
        LocalTime start = request.startTime();
        LocalTime end = request.endTime();
        if (!end.isAfter(start)) {
            throw new InvalidRequestException(LocalizedMessage.of("error.overtime.time.order"));
        }
        checkStep("startTime", start);
        checkStep("endTime", end);
        // On a working day overtime only starts after the shift. Weekend and holiday: any time of the day
        if (workCalendar.isWorkingDay(request.workDate()) && start.isBefore(attendanceProperties.getWorkEndTime())) {
            throw new InvalidRequestException(LocalizedMessage.of("error.overtime.workday.afterShift",
                    String.valueOf(attendanceProperties.getWorkEndTime())));
        }
        checkNoOverlap(userId, request);
    }

    // A multiple of the hour step, counted from midnight (same rule as leave)
    private void checkStep(String name, LocalTime time) {
        double steps = time.toSecondOfDay() / SECONDS_PER_HOUR / leaveProperties.getHourStep();
        if (Math.abs(steps - Math.round(steps)) > 1e-9) {
            throw new InvalidRequestException(LocalizedMessage.of("error.overtime.time.step", name,
                    String.valueOf(leaveProperties.getHourStep())));
        }
    }

    // Two requests clash when their time ranges on the same day share some time (touching ends is fine)
    private void checkNoOverlap(Long userId, CreateOvertimeRequestRequest request) {
        List<OvertimeRequest> others = overtimeRequestRepository.findByUserIdAndWorkDateAndStatusIn(
                userId, request.workDate(), BLOCKING_STATUSES);
        for (OvertimeRequest other : others) {
            if (request.startTime().isBefore(other.getEndTime()) && other.getStartTime().isBefore(request.endTime())) {
                throw new ConflictException(LocalizedMessage.of("error.overtime.overlap", String.valueOf(other.getId())));
            }
        }
    }
}
