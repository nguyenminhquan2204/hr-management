package com.hrmanagement.feature.holiday;

import org.springframework.stereotype.Service;

import com.hrmanagement.config.AttendanceProperties;
import com.hrmanagement.exception.InvalidRequestException;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Service
public class WorkCalendarImpl implements WorkCalendar {

    private final HolidayRepository holidayRepository;
    private final AttendanceProperties attendanceProperties;

    public WorkCalendarImpl(HolidayRepository holidayRepository, AttendanceProperties attendanceProperties) {
        this.holidayRepository = holidayRepository;
        this.attendanceProperties = attendanceProperties;
    }

    @Override
    public boolean isWorkingDay(LocalDate date) {
        return isWorkingWeekday(date) && !isHoliday(date);
    }

    @Override
    public boolean isHoliday(LocalDate date) {
        return holidayRepository.existsByHolidayDate(date);
    }

    @Override
    public List<LocalDate> workingDaysBetween(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new InvalidRequestException("'from' date must not be after 'to' date");
        }
        // One query for the whole range, not one per day
        Set<LocalDate> holidays = Set.copyOf(holidayRepository.findHolidayDatesBetween(from, to));
        return Stream.iterate(from, day -> !day.isAfter(to), day -> day.plusDays(1))
                .filter(this::isWorkingWeekday)
                .filter(day -> !holidays.contains(day))
                .toList();
    }

    @Override
    public double standardHours() {
        return attendanceProperties.standardHours();
    }

    private boolean isWorkingWeekday(LocalDate date) {
        return attendanceProperties.getWorkingDays().contains(date.getDayOfWeek());
    }
}
