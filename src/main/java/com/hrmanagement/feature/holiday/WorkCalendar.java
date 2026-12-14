package com.hrmanagement.feature.holiday;

import java.time.LocalDate;
import java.util.List;

/** Answers "is this a working day?" using the weekly schedule (config) and holidays (DB). */
public interface WorkCalendar {

    /** True when the day is in app.attendance.working-days and is not a holiday. */
    boolean isWorkingDay(LocalDate date);

    /** True when the date is a holiday (even if it falls on a weekend). */
    boolean isHoliday(LocalDate date);

    /** Working days from..to, both included, oldest first. Throws if from is after to. */
    List<LocalDate> workingDaysBetween(LocalDate from, LocalDate to);

    /** Standard working hours of one working day (default 8.0). */
    double standardHours();
}
