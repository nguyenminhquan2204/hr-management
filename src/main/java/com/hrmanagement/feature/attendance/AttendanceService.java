package com.hrmanagement.feature.attendance;

import org.springframework.data.domain.Pageable;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.attendance.dto.AttendanceResponse;
import com.hrmanagement.feature.attendance.dto.CreateAttendanceRequest;
import com.hrmanagement.feature.attendance.dto.UpdateAttendanceRequest;

public interface AttendanceService {

    AttendanceResponse create(CreateAttendanceRequest request);

    AttendanceResponse update(UpdateAttendanceRequest request);

    AttendanceResponse getById(Long id);

    ResultPaginationDTO getAll(Pageable pageable);

    void delete(Long id);

    /** Records today's check-in for the user with this email. */
    AttendanceResponse checkIn(String email);

    /** Records today's check-out for the user with this email. */
    AttendanceResponse checkOut(String email);
}
