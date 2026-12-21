package com.hrmanagement.feature.statistic.summary;

import com.hrmanagement.feature.statistic.summary.calc.MonthlyTotals;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface AttendanceDailySummaryRepository extends JpaRepository<AttendanceDailySummary, Long> {

    List<AttendanceDailySummary> findByUserIdInAndWorkDateBetween(
            Collection<Long> userIds, LocalDate from, LocalDate to);

    /** One aggregate query for a user and a date range (both ends included). Always returns one row. */
    @Query("""
            SELECT new com.hrmanagement.feature.statistic.summary.calc.MonthlyTotals(
                COALESCE(SUM(s.workedHours), 0.0),
                COALESCE(SUM(s.overtimeHours), 0.0),
                COALESCE(SUM(s.paidLeaveHours), 0.0),
                COALESCE(SUM(s.unpaidLeaveHours), 0.0),
                COUNT(CASE WHEN s.late = true THEN 1 END),
                COUNT(CASE WHEN s.earlyLeave = true THEN 1 END),
                COUNT(CASE WHEN s.incomplete = true THEN 1 END),
                MAX(s.workDate))
            FROM AttendanceDailySummary s
            WHERE s.user.id = :userId AND s.workDate BETWEEN :from AND :to
            """)
    MonthlyTotals sumByUserAndRange(@Param("userId") Long userId,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Total paid leave hours of a user in a date range (both ends included). 0 when there is no row. */
    @Query("""
            SELECT COALESCE(SUM(s.paidLeaveHours), 0.0)
            FROM AttendanceDailySummary s
            WHERE s.user.id = :userId AND s.workDate BETWEEN :from AND :to
            """)
    double sumPaidLeaveHours(@Param("userId") Long userId,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Newest day the job has written, or null when the table is empty. */
    @Query("SELECT MAX(s.workDate) FROM AttendanceDailySummary s")
    LocalDate findLastWorkDate();
}
