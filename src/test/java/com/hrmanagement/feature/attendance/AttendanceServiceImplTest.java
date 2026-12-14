package com.hrmanagement.feature.attendance;

import static org.mockito.ArgumentMatchers.anyLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.exception.DuplicateResourceException;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.ResourceNotFoundException;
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
import java.util.List;
import java.util.Optional;

import org.springframework.security.core.context.SecurityContextHolder;

import com.hrmanagement.common.TestDataFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceImplTest {

    private static final LocalDate DAY = LocalDate.of(2026, 3, 2);

    @Mock
    private AttendanceRepository attendanceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RecomputeService recomputeService;

    private AttendanceServiceImpl attendanceService;

    @BeforeEach
    void setUp() {
        // Real properties object: default work start time is 09:00
        attendanceService = new AttendanceServiceImpl(
                attendanceRepository, userRepository, new AttendanceProperties(), Clock.systemDefaultZone(),
                recomputeService);
    }

    // ========== create ==========

    @Test
    @DisplayName("create - success: saves record and returns response")
    void create_success_returnsResponse() {
        User user = buildUser(1L, "Alice");
        CreateAttendanceRequest request = new CreateAttendanceRequest(
                1L, DAY, LocalTime.of(8, 30), LocalTime.of(17, 30), null);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(attendanceRepository.existsByUserIdAndWorkDate(1L, DAY)).thenReturn(false);
        when(attendanceRepository.save(any(Attendance.class)))
                .thenAnswer(inv -> withId(inv.getArgument(0), 10L));

        AttendanceResponse response = attendanceService.create(request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.userId()).isEqualTo(1L);
        assertThat(response.userName()).isEqualTo("Alice");
        assertThat(response.status()).isEqualTo(AttendanceStatusEnum.PRESENT);
        // Statistics are refreshed for the created day (the service itself decides if it is past)
        verify(recomputeService).recomputeIfPast(1L, DAY);
    }

    @Test
    @DisplayName("create - check-in after start time: status is LATE")
    void create_lateCheckIn_statusLate() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(buildUser(1L, "Alice")));
        when(attendanceRepository.save(any(Attendance.class)))
                .thenAnswer(inv -> withId(inv.getArgument(0), 10L));

        AttendanceResponse response = attendanceService.create(
                new CreateAttendanceRequest(1L, DAY, LocalTime.of(9, 15), null, null));

        assertThat(response.status()).isEqualTo(AttendanceStatusEnum.LATE);
    }

    @Test
    @DisplayName("create - no check-in and no status: status is ABSENT")
    void create_noCheckIn_statusAbsent() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(buildUser(1L, "Alice")));
        when(attendanceRepository.save(any(Attendance.class)))
                .thenAnswer(inv -> withId(inv.getArgument(0), 10L));

        AttendanceResponse response = attendanceService.create(
                new CreateAttendanceRequest(1L, DAY, null, null, null));

        assertThat(response.status()).isEqualTo(AttendanceStatusEnum.ABSENT);
    }

    @Test
    @DisplayName("create - explicit status: keeps the given status")
    void create_explicitStatus_keepsStatus() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(buildUser(1L, "Alice")));
        when(attendanceRepository.save(any(Attendance.class)))
                .thenAnswer(inv -> withId(inv.getArgument(0), 10L));

        AttendanceResponse response = attendanceService.create(
                new CreateAttendanceRequest(1L, DAY, null, null, AttendanceStatusEnum.ON_LEAVE));

        assertThat(response.status()).isEqualTo(AttendanceStatusEnum.ON_LEAVE);
    }

    @Test
    @DisplayName("create - duplicate user and date: throws DuplicateResourceException")
    void create_duplicate_throwsDuplicateResourceException() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(buildUser(1L, "Alice")));
        when(attendanceRepository.existsByUserIdAndWorkDate(1L, DAY)).thenReturn(true);

        assertThatThrownBy(() -> attendanceService.create(
                new CreateAttendanceRequest(1L, DAY, LocalTime.of(8, 0), null, null)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(attendanceRepository, never()).save(any());
    }

    @Test
    @DisplayName("create - user not found: throws ResourceNotFoundException")
    void create_userNotFound_throwsResourceNotFoundException() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> attendanceService.create(
                new CreateAttendanceRequest(99L, DAY, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(attendanceRepository, never()).save(any());
    }

    @Test
    @DisplayName("create - check-out before check-in: throws InvalidRequestException")
    void create_checkOutBeforeCheckIn_throwsInvalidRequestException() {
        assertThatThrownBy(() -> attendanceService.create(new CreateAttendanceRequest(
                1L, DAY, LocalTime.of(17, 0), LocalTime.of(8, 0), null)))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("create - check-out without check-in: throws InvalidRequestException")
    void create_checkOutWithoutCheckIn_throwsInvalidRequestException() {
        assertThatThrownBy(() -> attendanceService.create(new CreateAttendanceRequest(
                1L, DAY, null, LocalTime.of(17, 0), null)))
                .isInstanceOf(InvalidRequestException.class);
    }

    // ========== getById ==========

    @Test
    @DisplayName("getById - found: returns response")
    void getById_found_returnsResponse() {
        Attendance attendance = buildAttendance(5L, buildUser(1L, "Alice"));
        when(attendanceRepository.findById(5L)).thenReturn(Optional.of(attendance));

        AttendanceResponse response = attendanceService.getById(5L);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.workDate()).isEqualTo(DAY);
    }

    @Test
    @DisplayName("getById - not found: throws ResourceNotFoundException")
    void getById_notFound_throwsResourceNotFoundException() {
        when(attendanceRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> attendanceService.getById(5L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ========== getAll ==========

    @Test
    @DisplayName("getAll - has records: returns page with items")
    void getAll_hasRecords_returnsList() {
        PageRequest pageable = PageRequest.of(0, 10);
        Attendance attendance = buildAttendance(5L, buildUser(1L, "Alice"));
        when(attendanceRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(attendance), pageable, 1));

        ResultPaginationDTO result = attendanceService.getAll(pageable);

        assertThat(result.result()).hasSize(1);
        assertThat(result.meta().total()).isEqualTo(1);
    }

    @Test
    @DisplayName("getAll - no records: returns empty list")
    void getAll_noRecords_returnsEmptyList() {
        PageRequest pageable = PageRequest.of(0, 10);
        when(attendanceRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        ResultPaginationDTO result = attendanceService.getAll(pageable);

        assertThat(result.result()).isEmpty();
        assertThat(result.meta().total()).isZero();
    }

    // ========== update ==========

    @Test
    @DisplayName("update - success: updates times and derives status")
    void update_success_returnsUpdatedResponse() {
        Attendance attendance = buildAttendance(5L, buildUser(1L, "Alice"));
        when(attendanceRepository.findById(5L)).thenReturn(Optional.of(attendance));
        when(attendanceRepository.save(attendance)).thenReturn(attendance);

        AttendanceResponse response = attendanceService.update(new UpdateAttendanceRequest(
                5L, LocalTime.of(10, 0), LocalTime.of(18, 0), null));

        assertThat(response.checkInTime()).isEqualTo(LocalTime.of(10, 0));
        assertThat(response.checkOutTime()).isEqualTo(LocalTime.of(18, 0));
        assertThat(response.status()).isEqualTo(AttendanceStatusEnum.LATE);
        verify(recomputeService).recomputeIfPast(1L, DAY);
    }

    @Test
    @DisplayName("update - not found: throws ResourceNotFoundException")
    void update_notFound_throwsResourceNotFoundException() {
        when(attendanceRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> attendanceService.update(
                new UpdateAttendanceRequest(5L, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("update - check-out before check-in: throws InvalidRequestException")
    void update_checkOutBeforeCheckIn_throwsInvalidRequestException() {
        when(attendanceRepository.findById(5L))
                .thenReturn(Optional.of(buildAttendance(5L, buildUser(1L, "Alice"))));

        assertThatThrownBy(() -> attendanceService.update(new UpdateAttendanceRequest(
                5L, LocalTime.of(17, 0), LocalTime.of(8, 0), null)))
                .isInstanceOf(InvalidRequestException.class);
        verify(attendanceRepository, never()).save(any());
    }

    // ========== delete ==========

    @Test
    @DisplayName("delete - success: soft-deletes the record and does not remove the row")
    void delete_success_softDeletesRecord() {
        TestDataFactory.actAsUser(42L);
        Attendance entity = buildAttendance(5L, buildUser(1L, "Alice"));
        when(attendanceRepository.findById(5L)).thenReturn(java.util.Optional.of(entity));

        attendanceService.delete(5L);

        SecurityContextHolder.clearContext();

        assertThat(entity.isDeleted()).isTrue();
        assertThat(entity.getDeletedBy()).isEqualTo(42L);
        verify(attendanceRepository, never()).deleteById(anyLong());
        verify(recomputeService).recomputeIfPast(1L, DAY);
    }

    @Test
    @DisplayName("delete - not found: throws ResourceNotFoundException")
    void delete_notFound_throwsResourceNotFoundException() {
        when(attendanceRepository.findById(5L)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> attendanceService.delete(5L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(attendanceRepository, never()).deleteById(any());
    }

    // ========== helpers ==========

    private User buildUser(Long id, String name) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        return user;
    }

    private Attendance buildAttendance(Long id, User user) {
        Attendance attendance = new Attendance();
        attendance.setId(id);
        attendance.setUser(user);
        attendance.setWorkDate(DAY);
        attendance.setCheckInTime(LocalTime.of(8, 30));
        attendance.setStatus(AttendanceStatusEnum.PRESENT);
        return attendance;
    }

    private Attendance withId(Attendance attendance, Long id) {
        attendance.setId(id);
        return attendance;
    }
}
