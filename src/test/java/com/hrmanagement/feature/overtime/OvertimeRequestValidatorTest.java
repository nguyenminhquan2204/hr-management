package com.hrmanagement.feature.overtime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.config.properties.LeaveProperties;
import com.hrmanagement.exception.ConflictException;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.feature.holiday.calendar.WorkCalendar;
import com.hrmanagement.feature.overtime.dto.CreateOvertimeRequestRequest;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** Rules of ADR-005 3.4. Shift 09:00-18:00, hour step 0.5. Mon 2026-12-14 is a working day, Sat 12-19 is not. */
@ExtendWith(MockitoExtension.class)
class OvertimeRequestValidatorTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);
    private static final LocalDate SATURDAY = LocalDate.of(2026, 12, 19);

    @Mock
    private OvertimeRequestRepository repository;
    @Mock
    private WorkCalendar workCalendar;

    private OvertimeRequestValidator validator;

    @BeforeEach
    void setUp() {
        validator = new OvertimeRequestValidator(repository, workCalendar,
                new AttendanceProperties(), new LeaveProperties());
        lenient().when(workCalendar.isWorkingDay(MONDAY)).thenReturn(true);
        lenient().when(workCalendar.isWorkingDay(SATURDAY)).thenReturn(false);
        lenient().when(repository.findByUserIdAndWorkDateAndStatusIn(any(), any(), any())).thenReturn(List.of());
    }

    private CreateOvertimeRequestRequest request(LocalDate date, String start, String end) {
        return new CreateOvertimeRequestRequest(date, LocalTime.parse(start), LocalTime.parse(end), null);
    }

    private OvertimeRequest existing(long id, String start, String end) {
        OvertimeRequest other = new OvertimeRequest();
        other.setStartTime(LocalTime.parse(start));
        other.setEndTime(LocalTime.parse(end));
        ReflectionTestUtils.setField(other, "id", id);
        return other;
    }

    @Test
    @DisplayName("working day: starting exactly at the end of the shift is fine")
    void workday_startAtShiftEnd_ok() {
        assertThatCode(() -> validator.validate(1L, request(MONDAY, "18:00", "20:30"))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("working day: starting before the end of the shift is refused (400)")
    void workday_startBeforeShiftEnd_rejected() {
        assertThatThrownBy(() -> validator.validate(1L, request(MONDAY, "17:30", "20:00")))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("weekend: any time of the day is fine")
    void weekend_anyTime_ok() {
        assertThatCode(() -> validator.validate(1L, request(SATURDAY, "08:00", "12:00"))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("end must be after start (400)")
    void endNotAfterStart_rejected() {
        assertThatThrownBy(() -> validator.validate(1L, request(SATURDAY, "10:00", "10:00")))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> validator.validate(1L, request(SATURDAY, "11:00", "10:00")))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("times must be a multiple of the hour step, 0.5 h (400)")
    void notMultipleOfStep_rejected() {
        assertThatThrownBy(() -> validator.validate(1L, request(SATURDAY, "10:15", "12:00")))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> validator.validate(1L, request(SATURDAY, "10:00", "12:10")))
                .isInstanceOf(InvalidRequestException.class);
        assertThatCode(() -> validator.validate(1L, request(SATURDAY, "10:30", "12:00"))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("overlap with another request of the same user is 409, touching ends is fine")
    void overlap_conflict_butTouchingOk() {
        when(repository.findByUserIdAndWorkDateAndStatusIn(eq(1L), eq(SATURDAY), any()))
                .thenReturn(List.of(existing(7, "10:00", "12:00")));

        assertThatThrownBy(() -> validator.validate(1L, request(SATURDAY, "11:00", "13:00")))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> validator.validate(1L, request(SATURDAY, "09:00", "10:30")))
                .isInstanceOf(ConflictException.class);
        assertThatCode(() -> validator.validate(1L, request(SATURDAY, "12:00", "13:00"))).doesNotThrowAnyException();
        assertThatCode(() -> validator.validate(1L, request(SATURDAY, "08:00", "10:00"))).doesNotThrowAnyException();
    }
}
