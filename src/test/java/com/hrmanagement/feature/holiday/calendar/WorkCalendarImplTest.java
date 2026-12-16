package com.hrmanagement.feature.holiday.calendar;

import com.hrmanagement.feature.holiday.HolidayRepository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkCalendarImplTest {

    // 2026-12-14 is a Monday
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);
    private static final LocalDate SATURDAY = LocalDate.of(2026, 12, 19);
    private static final LocalDate SUNDAY = LocalDate.of(2026, 12, 20);

    @Mock
    private HolidayRepository holidayRepository;

    private final AttendanceProperties properties = new AttendanceProperties();

    private WorkCalendarImpl calendar() {
        return new WorkCalendarImpl(holidayRepository, properties);
    }

    // ========== isWorkingDay ==========

    @Test
    @DisplayName("isWorkingDay - true: normal weekday that is not a holiday")
    void isWorkingDay_weekday_returnsTrue() {
        when(holidayRepository.existsByHolidayDate(MONDAY)).thenReturn(false);

        assertThat(calendar().isWorkingDay(MONDAY)).isTrue();
    }

    @Test
    @DisplayName("isWorkingDay - false: Saturday and Sunday, without a holiday query")
    void isWorkingDay_weekend_returnsFalse() {
        WorkCalendarImpl calendar = calendar();

        assertThat(calendar.isWorkingDay(SATURDAY)).isFalse();
        assertThat(calendar.isWorkingDay(SUNDAY)).isFalse();
        verify(holidayRepository, never()).existsByHolidayDate(any());
    }

    @Test
    @DisplayName("isWorkingDay - false: holiday in the middle of the week")
    void isWorkingDay_midWeekHoliday_returnsFalse() {
        LocalDate wednesday = MONDAY.plusDays(2);
        when(holidayRepository.existsByHolidayDate(wednesday)).thenReturn(true);

        assertThat(calendar().isWorkingDay(wednesday)).isFalse();
    }

    @Test
    @DisplayName("isWorkingDay - true: Saturday when config says Saturday is a working day")
    void isWorkingDay_customWorkingDays_saturdayWorks() {
        properties.setWorkingDays(Set.of(DayOfWeek.MONDAY, DayOfWeek.SATURDAY));
        when(holidayRepository.existsByHolidayDate(SATURDAY)).thenReturn(false);

        WorkCalendarImpl calendar = calendar();

        assertThat(calendar.isWorkingDay(SATURDAY)).isTrue();
        assertThat(calendar.isWorkingDay(MONDAY.plusDays(1))).isFalse();
    }

    // ========== isHoliday ==========

    @Test
    @DisplayName("isHoliday - true: a holiday on a weekend is still a holiday")
    void isHoliday_weekendHoliday_returnsTrue() {
        when(holidayRepository.existsByHolidayDate(SATURDAY)).thenReturn(true);

        assertThat(calendar().isHoliday(SATURDAY)).isTrue();
    }

    // ========== workingDaysBetween ==========

    @Test
    @DisplayName("workingDaysBetween - Monday to Sunday returns 5 weekdays")
    void workingDaysBetween_fullWeek_returnsFiveDays() {
        when(holidayRepository.findHolidayDatesBetween(MONDAY, SUNDAY)).thenReturn(List.of());

        List<LocalDate> days = calendar().workingDaysBetween(MONDAY, SUNDAY);

        assertThat(days).containsExactly(
                MONDAY, MONDAY.plusDays(1), MONDAY.plusDays(2), MONDAY.plusDays(3), MONDAY.plusDays(4));
    }

    @Test
    @DisplayName("workingDaysBetween - skips a mid-week holiday")
    void workingDaysBetween_withHoliday_skipsIt() {
        LocalDate wednesday = MONDAY.plusDays(2);
        when(holidayRepository.findHolidayDatesBetween(MONDAY, SUNDAY)).thenReturn(List.of(wednesday));

        List<LocalDate> days = calendar().workingDaysBetween(MONDAY, SUNDAY);

        assertThat(days).hasSize(4).doesNotContain(wednesday);
    }

    @Test
    @DisplayName("workingDaysBetween - range across a month boundary (Dec 29 to Jan 4)")
    void workingDaysBetween_acrossMonths_countsCorrectly() {
        LocalDate from = LocalDate.of(2026, 12, 29); // Tuesday
        LocalDate to = LocalDate.of(2027, 1, 4);     // Monday
        when(holidayRepository.findHolidayDatesBetween(from, to))
                .thenReturn(List.of(LocalDate.of(2027, 1, 1)));

        List<LocalDate> days = calendar().workingDaysBetween(from, to);

        // Tue 29, Wed 30, Thu 31, (Fri 1 is a holiday), (Sat, Sun), Mon 4
        assertThat(days).containsExactly(
                LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 30),
                LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 4));
    }

    @Test
    @DisplayName("workingDaysBetween - same day: one element on a working day, none on a weekend")
    void workingDaysBetween_sameDay_works() {
        when(holidayRepository.findHolidayDatesBetween(MONDAY, MONDAY)).thenReturn(List.of());
        when(holidayRepository.findHolidayDatesBetween(SATURDAY, SATURDAY)).thenReturn(List.of());

        WorkCalendarImpl calendar = calendar();

        assertThat(calendar.workingDaysBetween(MONDAY, MONDAY)).containsExactly(MONDAY);
        assertThat(calendar.workingDaysBetween(SATURDAY, SATURDAY)).isEmpty();
    }

    @Test
    @DisplayName("workingDaysBetween - 400: from after to")
    void workingDaysBetween_fromAfterTo_throws() {
        WorkCalendarImpl calendar = calendar();

        assertThatThrownBy(() -> calendar.workingDaysBetween(SUNDAY, MONDAY))
                .isInstanceOf(InvalidRequestException.class);
    }

    // ========== dayTypesBetween ==========

    @Test
    @DisplayName("dayTypesBetween - WORKDAY, WEEKEND and HOLIDAY; a holiday on a weekend is HOLIDAY")
    void dayTypesBetween_mixedRange() {
        LocalDate wednesday = MONDAY.plusDays(2);
        when(holidayRepository.findHolidayDatesBetween(MONDAY, SUNDAY))
                .thenReturn(List.of(wednesday, SATURDAY));

        Map<LocalDate, DayTypeEnum> types = calendar().dayTypesBetween(MONDAY, SUNDAY);

        assertThat(types).hasSize(7);
        assertThat(types.get(MONDAY)).isEqualTo(DayTypeEnum.WORKDAY);
        assertThat(types.get(wednesday)).isEqualTo(DayTypeEnum.HOLIDAY);
        assertThat(types.get(SATURDAY)).isEqualTo(DayTypeEnum.HOLIDAY);
        assertThat(types.get(SUNDAY)).isEqualTo(DayTypeEnum.WEEKEND);
    }

    @Test
    @DisplayName("dayTypesBetween - 400: from after to")
    void dayTypesBetween_fromAfterTo_throws() {
        WorkCalendarImpl calendar = calendar();

        assertThatThrownBy(() -> calendar.dayTypesBetween(SUNDAY, MONDAY))
                .isInstanceOf(InvalidRequestException.class);
    }

    // ========== standardHours ==========

    @Test
    @DisplayName("standardHours - 8.0 by default, follows the shift config")
    void standardHours_followsConfig() {
        WorkCalendarImpl calendar = calendar();
        assertThat(calendar.standardHours()).isEqualTo(8.0);

        properties.setWorkEndTime(LocalTime.of(17, 0));
        assertThat(calendar.standardHours()).isEqualTo(7.0);
    }
}
