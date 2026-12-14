package com.hrmanagement.feature.statistic;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface AttendanceDailySummaryRepository extends JpaRepository<AttendanceDailySummary, Long> {

    List<AttendanceDailySummary> findByUserIdInAndWorkDateBetween(
            Collection<Long> userIds, LocalDate from, LocalDate to);

    /** Newest day the job has written, or null when the table is empty. */
    @Query("SELECT MAX(s.workDate) FROM AttendanceDailySummary s")
    LocalDate findLastWorkDate();
}
