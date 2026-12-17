package com.hrmanagement.feature.holiday.calendar;

import com.hrmanagement.feature.holiday.HolidayRepository;

import org.springframework.stereotype.Service;

import com.hrmanagement.config.properties.AttendanceProperties;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.LocalizedMessage;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
            throw new InvalidRequestException(LocalizedMessage.of("error.range.fromAfterTo"));
        }
        // One query for the whole range, not one per day
        Set<LocalDate> holidays = Set.copyOf(holidayRepository.findHolidayDatesBetween(from, to));
        return Stream.iterate(from, day -> !day.isAfter(to), day -> day.plusDays(1))
                .filter(this::isWorkingWeekday)
                .filter(day -> !holidays.contains(day))
                .toList();
    }

    @Override
    public Map<LocalDate, DayTypeEnum> dayTypesBetween(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new InvalidRequestException(LocalizedMessage.of("error.range.fromAfterTo"));
        }
        Set<LocalDate> holidays = Set.copyOf(holidayRepository.findHolidayDatesBetween(from, to));
        Map<LocalDate, DayTypeEnum> types = new HashMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            if (holidays.contains(day)) {
                types.put(day, DayTypeEnum.HOLIDAY);
            } else {
                types.put(day, isWorkingWeekday(day) ? DayTypeEnum.WORKDAY : DayTypeEnum.WEEKEND);
            }
        }
        return types;
    }

    @Override
    public double standardHours() {
        return attendanceProperties.standardHours();
    }

    private boolean isWorkingWeekday(LocalDate date) {
        return attendanceProperties.getWorkingDays().contains(date.getDayOfWeek());
    }
}
