package com.hrmanagement.feature.attendance;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.attendance.dto.AttendanceResponse;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.util.constant.AttendanceStatusEnum;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit tests for check-in / check-out. The clock is fixed so results do not depend on real time. */
@ExtendWith(MockitoExtension.class)
class AttendanceCheckInServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 2);
    private static final String EMAIL = "alice@example.com";

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.hrmanagement.feature.statistic.summary.RecomputeService recomputeService;

    private AttendanceServiceImpl service;
    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setName("Alice");
        setClock("2026-03-02T08:30:00Z");
    }

    private void setClock(String instant) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
        service = new AttendanceServiceImpl(
                attendanceRepository, userRepository, new AttendanceProperties(), clock, recomputeService);
    }

    // ========== checkIn ==========

    @Test
    @DisplayName("checkIn - first time today before 09:00: creates PRESENT record")
    void checkIn_firstTime_createsPresentRecord() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attendanceRepository.findByUserIdAndWorkDate(1L, TODAY)).thenReturn(Optional.empty());
        when(attendanceRepository.save(any(Attendance.class))).thenAnswer(inv -> inv.getArgument(0));

        AttendanceResponse response = service.checkIn(EMAIL);

        assertThat(response.workDate()).isEqualTo(TODAY);
        assertThat(response.checkInTime()).isEqualTo(LocalTime.of(8, 30));
        assertThat(response.status()).isEqualTo(AttendanceStatusEnum.PRESENT);
    }

    @Test
    @DisplayName("checkIn - after 09:00: status is LATE")
    void checkIn_afterStartTime_statusLate() {
        setClock("2026-03-02T09:45:00Z");
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attendanceRepository.findByUserIdAndWorkDate(1L, TODAY)).thenReturn(Optional.empty());
        when(attendanceRepository.save(any(Attendance.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.checkIn(EMAIL).status()).isEqualTo(AttendanceStatusEnum.LATE);
    }

    @Test
    @DisplayName("checkIn - HR already created an ABSENT record: fills the check-in time")
    void checkIn_existingAbsentRecord_fillsCheckIn() {
        Attendance absent = record(null, null, AttendanceStatusEnum.ABSENT);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attendanceRepository.findByUserIdAndWorkDate(1L, TODAY)).thenReturn(Optional.of(absent));
        when(attendanceRepository.save(absent)).thenReturn(absent);

        AttendanceResponse response = service.checkIn(EMAIL);

        assertThat(response.checkInTime()).isEqualTo(LocalTime.of(8, 30));
        assertThat(response.status()).isEqualTo(AttendanceStatusEnum.PRESENT);
    }

    @Test
    @DisplayName("checkIn - repeated: overwrites check-in time and clears check-out")
    void checkIn_repeated_overwritesTimes() {
        setClock("2026-03-02T10:00:00Z");
        Attendance existing = record(LocalTime.of(8, 0), LocalTime.of(9, 30), AttendanceStatusEnum.PRESENT);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attendanceRepository.findByUserIdAndWorkDate(1L, TODAY)).thenReturn(Optional.of(existing));
        when(attendanceRepository.save(existing)).thenReturn(existing);

        AttendanceResponse response = service.checkIn(EMAIL);

        assertThat(response.checkInTime()).isEqualTo(LocalTime.of(10, 0));
        assertThat(response.checkOutTime()).isNull();
    }

    @Test
    @DisplayName("checkIn - day marked ON_LEAVE: throws InvalidRequestException")
    void checkIn_onLeave_throwsInvalidRequest() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attendanceRepository.findByUserIdAndWorkDate(1L, TODAY)).thenReturn(
                Optional.of(record(null, null, AttendanceStatusEnum.ON_LEAVE)));

        assertThatThrownBy(() -> service.checkIn(EMAIL))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("checkIn - user not found: throws ResourceNotFoundException")
    void checkIn_userNotFound_throwsNotFound() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkIn(EMAIL))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ========== checkOut ==========

    @Test
    @DisplayName("checkOut - after check-in: sets check-out time")
    void checkOut_afterCheckIn_setsCheckOut() {
        setClock("2026-03-02T17:30:00Z");
        Attendance today = record(LocalTime.of(8, 30), null, AttendanceStatusEnum.PRESENT);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attendanceRepository.findByUserIdAndWorkDate(1L, TODAY)).thenReturn(Optional.of(today));
        when(attendanceRepository.save(today)).thenReturn(today);

        AttendanceResponse response = service.checkOut(EMAIL);

        assertThat(response.checkOutTime()).isEqualTo(LocalTime.of(17, 30));
    }

    @Test
    @DisplayName("checkOut - no record today: throws InvalidRequestException")
    void checkOut_noRecord_throwsInvalidRequest() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attendanceRepository.findByUserIdAndWorkDate(1L, TODAY)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkOut(EMAIL))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("checkOut - record has no check-in: throws InvalidRequestException")
    void checkOut_noCheckIn_throwsInvalidRequest() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attendanceRepository.findByUserIdAndWorkDate(1L, TODAY)).thenReturn(
                Optional.of(record(null, null, AttendanceStatusEnum.ABSENT)));

        assertThatThrownBy(() -> service.checkOut(EMAIL))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("checkOut - repeated: overwrites check-out time")
    void checkOut_repeated_overwritesCheckOut() {
        setClock("2026-03-02T18:00:00Z");
        Attendance existing = record(LocalTime.of(8, 0), LocalTime.of(17, 0), AttendanceStatusEnum.PRESENT);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attendanceRepository.findByUserIdAndWorkDate(1L, TODAY)).thenReturn(Optional.of(existing));
        when(attendanceRepository.save(existing)).thenReturn(existing);

        AttendanceResponse response = service.checkOut(EMAIL);

        assertThat(response.checkOutTime()).isEqualTo(LocalTime.of(18, 0));
    }

    // ========== helpers ==========

    private Attendance record(LocalTime checkIn, LocalTime checkOut, AttendanceStatusEnum status) {
        Attendance attendance = new Attendance();
        attendance.setId(7L);
        attendance.setUser(user);
        attendance.setWorkDate(TODAY);
        attendance.setCheckInTime(checkIn);
        attendance.setCheckOutTime(checkOut);
        attendance.setStatus(status);
        return attendance;
    }
}
