package com.hrmanagement.feature.holiday;

import com.hrmanagement.feature.holiday.calendar.WorkCalendar;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface HolidayRepository extends JpaRepository<Holiday, Long> {

    boolean existsByHolidayDate(LocalDate holidayDate);

    boolean existsByHolidayDateAndIdNot(LocalDate holidayDate, Long id);

    Page<Holiday> findByHolidayDateBetween(LocalDate from, LocalDate to, Pageable pageable);

    /** Only the dates, so WorkCalendar can check a whole range with one query. */
    @Query("SELECT h.holidayDate FROM Holiday h WHERE h.holidayDate BETWEEN :from AND :to")
    List<LocalDate> findHolidayDatesBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
