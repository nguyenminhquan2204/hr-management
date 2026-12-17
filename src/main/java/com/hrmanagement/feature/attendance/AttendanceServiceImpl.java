package com.hrmanagement.feature.attendance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.exception.DuplicateResourceException;
import com.hrmanagement.exception.LocalizedMessage;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.security.SecurityUtil;
import com.hrmanagement.feature.attendance.dto.AttendanceResponse;
import com.hrmanagement.feature.attendance.dto.CreateAttendanceRequest;
import com.hrmanagement.feature.attendance.dto.UpdateAttendanceRequest;
import com.hrmanagement.feature.statistic.summary.RecomputeService;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.util.constant.AttendanceStatusEnum;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;

@Service
public class AttendanceServiceImpl implements AttendanceService {

    private static final Logger log = LoggerFactory.getLogger(AttendanceServiceImpl.class);

    private final AttendanceRepository attendanceRepository;
    private final UserRepository userRepository;
    private final AttendanceProperties attendanceProperties;
    private final Clock clock;
    private final RecomputeService recomputeService;

    public AttendanceServiceImpl(AttendanceRepository attendanceRepository,
            UserRepository userRepository,
            AttendanceProperties attendanceProperties,
            Clock clock,
            RecomputeService recomputeService) {
        this.attendanceRepository = attendanceRepository;
        this.userRepository = userRepository;
        this.attendanceProperties = attendanceProperties;
        this.clock = clock;
        this.recomputeService = recomputeService;
    }

    @Override
    @Transactional
    public AttendanceResponse create(CreateAttendanceRequest request) {
        validateTimes(request.checkInTime(), request.checkOutTime());

        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.userId()));

        // One record per user per day
        if (attendanceRepository.existsByUserIdAndWorkDate(user.getId(), request.workDate())) {
            throw new DuplicateResourceException("Attendance", "userId and workDate",
                    user.getId() + " / " + request.workDate());
        }

        Attendance attendance = newRecord(user, request.workDate());
        applyTimesAndStatus(attendance, request.checkInTime(), request.checkOutTime(), request.status());

        Attendance saved = attendanceRepository.save(attendance);
        log.info("Attendance created: id={}, userId={}, date={}",
                saved.getId(), user.getId(), saved.getWorkDate());
        // HR edit of a past day: refresh that day's statistics (today is left to the end-of-day job)
        recomputeService.recomputeIfPast(user.getId(), saved.getWorkDate());
        return AttendanceResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public AttendanceResponse update(UpdateAttendanceRequest request) {
        Attendance attendance = attendanceRepository.findById(request.id())
                .orElseThrow(() -> new ResourceNotFoundException("Attendance", "id", request.id()));

        validateTimes(request.checkInTime(), request.checkOutTime());
        applyTimesAndStatus(attendance, request.checkInTime(), request.checkOutTime(), request.status());

        Attendance saved = attendanceRepository.save(attendance);
        recomputeService.recomputeIfPast(saved.getUser().getId(), saved.getWorkDate());
        return AttendanceResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AttendanceResponse getById(Long id) {
        Attendance attendance = attendanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance", "id", id));
        return AttendanceResponse.fromEntity(attendance);
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPaginationDTO getAll(Pageable pageable) {
        Page<AttendanceResponse> page = attendanceRepository.findAll(pageable)
                .map(AttendanceResponse::fromEntity);
        return ResultPaginationDTO.fromPage(page);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Attendance entity = attendanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance", "id", id));
        // Soft delete: row stays in DB, hidden by @SQLRestriction, deleted_by comes from the caller
        entity.softDelete(SecurityUtil.getCurrentUserId().orElse(null));
        recomputeService.recomputeIfPast(entity.getUser().getId(), entity.getWorkDate());
    }

    @Override
    @Transactional
    public AttendanceResponse checkIn(String email) {
        User user = findUserByEmail(email);
        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);

        // Only active records are visible here; a soft-deleted one is ignored and a new record is created
        Attendance attendance = attendanceRepository.findByUserIdAndWorkDate(user.getId(), today)
                .orElseGet(() -> newRecord(user, today));

        // HR marked this day as leave: employee cannot check in
        if (attendance.getStatus() == AttendanceStatusEnum.ON_LEAVE) {
            throw new InvalidRequestException(LocalizedMessage.of("error.attendance.checkIn.onLeave"));
        }

        // Repeated check-in is allowed: overwrite the check-in time and clear the old check-out
        applyTimesAndStatus(attendance, now, null, null);
        Attendance saved = attendanceRepository.save(attendance);
        log.info("Check-in: userId={}, date={}", user.getId(), today);
        return AttendanceResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public AttendanceResponse checkOut(String email) {
        User user = findUserByEmail(email);
        LocalDate today = LocalDate.now(clock);

        Attendance attendance = attendanceRepository.findByUserIdAndWorkDate(user.getId(), today)
                .filter(a -> a.getCheckInTime() != null)
                .orElseThrow(() -> new InvalidRequestException(LocalizedMessage.of("error.attendance.checkOut.noCheckIn")));

        // Repeated check-out is allowed: overwrite the check-out time
        attendance.setCheckOutTime(LocalTime.now(clock));
        Attendance saved = attendanceRepository.save(attendance);
        log.info("Check-out: userId={}, date={}", user.getId(), today);
        return AttendanceResponse.fromEntity(saved);
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private Attendance newRecord(User user, LocalDate date) {
        Attendance attendance = new Attendance();
        attendance.setUser(user);
        attendance.setWorkDate(date);
        return attendance;
    }

    // Check-out without check-in, or check-out before check-in, is invalid
    private void validateTimes(LocalTime checkIn, LocalTime checkOut) {
        if (checkOut != null && checkIn == null) {
            throw new InvalidRequestException(LocalizedMessage.of("error.attendance.checkOutTime.needsCheckIn"));
        }
        if (checkOut != null && checkOut.isBefore(checkIn)) {
            throw new InvalidRequestException(LocalizedMessage.of("error.attendance.checkOutTime.beforeCheckIn"));
        }
    }

    private void applyTimesAndStatus(Attendance attendance, LocalTime checkIn,
            LocalTime checkOut, AttendanceStatusEnum status) {
        attendance.setCheckInTime(checkIn);
        attendance.setCheckOutTime(checkOut);
        attendance.setStatus(status != AttendanceStatusEnum.ON_LEAVE ? deriveStatus(checkIn) : status);
    }

    // No check-in = ABSENT; after the configured start time = LATE; else PRESENT
    private AttendanceStatusEnum deriveStatus(LocalTime checkIn) {
        if (checkIn == null) {
            return AttendanceStatusEnum.ABSENT;
        }
        return checkIn.isAfter(attendanceProperties.getWorkStartTime())
                ? AttendanceStatusEnum.LATE
                : AttendanceStatusEnum.PRESENT;
    }
}
