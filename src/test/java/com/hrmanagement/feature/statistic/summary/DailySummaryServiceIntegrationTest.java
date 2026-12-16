package com.hrmanagement.feature.statistic.summary;

import com.hrmanagement.feature.statistic.summary.calc.DailySummaryResult;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.attendance.Attendance;
import com.hrmanagement.feature.attendance.AttendanceRepository;
import com.hrmanagement.feature.attendance.AttendanceService;
import com.hrmanagement.feature.attendance.dto.CreateAttendanceRequest;
import com.hrmanagement.feature.attendance.dto.UpdateAttendanceRequest;
import com.hrmanagement.feature.holiday.Holiday;
import com.hrmanagement.feature.holiday.HolidayRepository;
import com.hrmanagement.feature.statistic.dto.RecomputeResponse;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.util.constant.AttendanceStatusEnum;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * Daily summary against a real MySQL database with a fixed clock:
 * "now" is Tuesday 2026-12-15 16:00 UTC, so Mon 12-14 is the last full day.
 * Mon 12-07 to Fri 12-11 and Mon 12-14 are weekdays, Sat 12-12 and Sun 12-13 are weekend.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(DailySummaryServiceIntegrationTest.FixedClockConfig.class)
class DailySummaryServiceIntegrationTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final LocalDate MON = LocalDate.of(2026, 12, 14);
    private static final LocalDate FRI = LocalDate.of(2026, 12, 11);
    private static final LocalDate THU = LocalDate.of(2026, 12, 10);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-15T16:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private DailySummaryService dailySummaryService;
    @Autowired
    private RecomputeService recomputeService;
    @Autowired
    private SummaryLeaveUsageProvider leaveUsageProvider;
    @Autowired
    private AttendanceService attendanceService;
    @Autowired
    private AttendanceDailySummaryRepository summaryRepository;
    @Autowired
    private AttendanceRepository attendanceRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private HolidayRepository holidayRepository;
    @Autowired
    private TestDataFactory testDataFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        testDataFactory.deleteAllData();
    }

    @AfterEach
    void cleanUp() {
        testDataFactory.deleteAllData();
    }

    // ========== helpers ==========

    /** Saves a user whose account is old enough to have summaries for the whole test range. */
    private User saveUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setName(email);
        User saved = userRepository.save(user);
        setCreatedAt(saved.getId(), "2026-01-01 12:00:00");
        return saved;
    }

    private void setCreatedAt(Long userId, String timestamp) {
        jdbcTemplate.update("UPDATE users SET created_at = ? WHERE id = ?", timestamp, userId);
    }

    private void saveAttendance(User user, LocalDate date, LocalTime in, LocalTime out) {
        Attendance attendance = new Attendance();
        attendance.setUser(user);
        attendance.setWorkDate(date);
        attendance.setCheckInTime(in);
        attendance.setCheckOutTime(out);
        attendance.setStatus(AttendanceStatusEnum.PRESENT);
        attendanceRepository.save(attendance);
    }

    private Map<LocalDate, AttendanceDailySummary> summariesOf(User user, LocalDate from, LocalDate to) {
        return summaryRepository.findByUserIdInAndWorkDateBetween(List.of(user.getId()), from, to).stream()
                .collect(Collectors.toMap(AttendanceDailySummary::getWorkDate, Function.identity()));
    }

    // ========== numbers ==========

    @Test
    @DisplayName("recompute - full, late+early, forgot check-out and absent days get the right numbers")
    void recompute_variousDays_rightNumbers() {
        User user = saveUser("alice@example.com");
        LocalDate d1 = LocalDate.of(2026, 12, 7);  // Mon: 08:50-18:10
        LocalDate d2 = LocalDate.of(2026, 12, 8);  // Tue: 09:20-17:30
        LocalDate d3 = LocalDate.of(2026, 12, 9);  // Wed: 09:00 only
        // Thu 12-10: no record
        saveAttendance(user, d1, LocalTime.of(8, 50), LocalTime.of(18, 10));
        saveAttendance(user, d2, LocalTime.of(9, 20), LocalTime.of(17, 30));
        saveAttendance(user, d3, LocalTime.of(9, 0), null);

        RecomputeResponse result = dailySummaryService.recompute(user.getId(), d1, THU);

        assertThat(result.processedUsers()).isEqualTo(1);
        assertThat(result.failedUsers()).isZero();
        assertThat(result.summaries()).isEqualTo(4);
        Map<LocalDate, AttendanceDailySummary> rows = summariesOf(user, d1, THU);
        assertThat(rows.get(d1).getWorkedHours()).isEqualTo(8.0);
        assertThat(rows.get(d1).getUnpaidLeaveHours()).isZero();
        assertThat(rows.get(d1).isLate()).isFalse();
        assertThat(rows.get(d2).getWorkedHours()).isCloseTo(7.1667, within(0.0001));
        assertThat(rows.get(d2).getUnpaidLeaveHours()).isCloseTo(0.8333, within(0.0001));
        assertThat(rows.get(d2).isLate()).isTrue();
        assertThat(rows.get(d2).isEarlyLeave()).isTrue();
        assertThat(rows.get(d3).getWorkedHours()).isZero();
        assertThat(rows.get(d3).getUnpaidLeaveHours()).isEqualTo(8.0);
        assertThat(rows.get(d3).isIncomplete()).isTrue();
        assertThat(rows.get(THU).getUnpaidLeaveHours()).isEqualTo(8.0);
        assertThat(rows.get(THU).isIncomplete()).isFalse();
        assertThat(rows.get(d1).getDayType()).isEqualTo(DayTypeEnum.WORKDAY);
        assertThat(rows.get(d1).getComputedAt()).isNotNull();
    }

    @Test
    @DisplayName("recompute - holiday and weekend rows are all zero with the right day type")
    void recompute_holidayAndWeekend_zeroRows() {
        User user = saveUser("bob@example.com");
        Holiday holiday = new Holiday();
        holiday.setHolidayDate(FRI);
        holiday.setName("Test holiday");
        holidayRepository.save(holiday);

        dailySummaryService.recompute(user.getId(), FRI, MON);

        Map<LocalDate, AttendanceDailySummary> rows = summariesOf(user, FRI, MON);
        assertThat(rows).hasSize(4);
        assertThat(rows.get(FRI).getDayType()).isEqualTo(DayTypeEnum.HOLIDAY);
        assertThat(rows.get(LocalDate.of(2026, 12, 12)).getDayType()).isEqualTo(DayTypeEnum.WEEKEND);
        assertThat(rows.get(LocalDate.of(2026, 12, 13)).getDayType()).isEqualTo(DayTypeEnum.WEEKEND);
        assertThat(rows.get(MON).getDayType()).isEqualTo(DayTypeEnum.WORKDAY);
        assertThat(rows.get(FRI).getUnpaidLeaveHours()).isZero();
        assertThat(rows.get(LocalDate.of(2026, 12, 12)).getUnpaidLeaveHours()).isZero();
        assertThat(rows.get(MON).getUnpaidLeaveHours()).isEqualTo(8.0);
    }

    // ========== idempotent and upsert ==========

    @Test
    @DisplayName("recompute twice: same rows, same ids, same numbers (idempotent)")
    void recompute_twice_sameResult() {
        User user = saveUser("carol@example.com");
        saveAttendance(user, THU, LocalTime.of(9, 20), LocalTime.of(18, 0));

        dailySummaryService.recompute(user.getId(), THU, MON);
        Map<LocalDate, AttendanceDailySummary> first = summariesOf(user, THU, MON);
        Map<LocalDate, Long> firstIds = first.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().getId()));
        double firstWorked = first.get(THU).getWorkedHours();

        dailySummaryService.recompute(user.getId(), THU, MON);
        Map<LocalDate, AttendanceDailySummary> second = summariesOf(user, THU, MON);

        assertThat(summaryRepository.count()).isEqualTo(first.size());
        assertThat(second.get(THU).getWorkedHours()).isEqualTo(firstWorked);
        second.forEach((date, row) -> assertThat(row.getId()).isEqualTo(firstIds.get(date)));
    }

    @Test
    @DisplayName("recompute after the attendance changed: the row is overwritten, not duplicated")
    void recompute_afterChange_overwrites() {
        User user = saveUser("dave@example.com");
        saveAttendance(user, THU, LocalTime.of(9, 20), LocalTime.of(18, 0));
        dailySummaryService.recompute(user.getId(), THU, THU);

        jdbcTemplate.update("UPDATE attendances SET check_in_time = '09:00:00' WHERE user_id = ?", user.getId());
        dailySummaryService.recompute(user.getId(), THU, THU);

        assertThat(summaryRepository.count()).isEqualTo(1);
        AttendanceDailySummary row = summariesOf(user, THU, THU).get(THU);
        assertThat(row.getWorkedHours()).isEqualTo(8.0);
        assertThat(row.isLate()).isFalse();
    }

    // ========== which users ==========

    @Test
    @DisplayName("recompute all users: a deleted user is skipped, a user created later only gets days from creation")
    void recompute_allUsers_skipsDeletedAndEarlyDays() {
        User old = saveUser("old@example.com");
        User fresh = saveUser("fresh@example.com");
        User deleted = saveUser("deleted@example.com");
        setCreatedAt(fresh.getId(), "2026-12-14 12:00:00");
        jdbcTemplate.update("UPDATE users SET deleted_at = NOW(6) WHERE id = ?", deleted.getId());

        RecomputeResponse result = dailySummaryService.recompute(null, THU, MON);

        assertThat(result.processedUsers()).isEqualTo(2);
        assertThat(summariesOf(old, THU, MON)).hasSize(5);
        assertThat(summariesOf(fresh, THU, MON)).containsOnlyKeys(MON);
        assertThat(summariesOf(deleted, THU, MON)).isEmpty();
    }

    // ========== end-of-day job ==========

    @Test
    @DisplayName("computeMissingDays - empty table: computes only today")
    void computeMissingDays_emptyTable_onlyToday() {
        User user = saveUser("erin@example.com");

        RecomputeResponse result = dailySummaryService.computeMissingDays();

        assertThat(result.summaries()).isEqualTo(1);
        assertThat(summariesOf(user, THU, TODAY)).containsOnlyKeys(TODAY);
    }

    @Test
    @DisplayName("computeMissingDays - fills every day after the newest summary up to today")
    void computeMissingDays_fillsGap() {
        User user = saveUser("frank@example.com");
        dailySummaryService.recompute(user.getId(), THU, FRI); // newest summary: Fri 12-11

        dailySummaryService.computeMissingDays();

        // Sat 12, Sun 13, Mon 14, Tue 15 added
        assertThat(summariesOf(user, THU, TODAY)).containsOnlyKeys(
                THU, FRI, LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 13), MON, TODAY);
    }

    @Test
    @DisplayName("computeMissingDays - run twice on the same day: same row count, today refreshed")
    void computeMissingDays_twice_sameCount() {
        User user = saveUser("gina@example.com");
        dailySummaryService.computeMissingDays();
        long first = summaryRepository.count();

        // The employee checks in after the first run: the second run must refresh today's row
        saveAttendance(user, TODAY, LocalTime.of(9, 0), LocalTime.of(18, 0));
        dailySummaryService.computeMissingDays();

        assertThat(summaryRepository.count()).isEqualTo(first);
        assertThat(summariesOf(user, TODAY, TODAY).get(TODAY).getWorkedHours()).isEqualTo(8.0);
    }

    // ========== validation ==========

    @Test
    @DisplayName("recompute - 400: from after to")
    void recompute_fromAfterTo_throws() {
        assertThatThrownBy(() -> dailySummaryService.recompute(null, MON, THU))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("recompute - 400: to is today or later")
    void recompute_toTodayOrFuture_throws() {
        assertThatThrownBy(() -> dailySummaryService.recompute(null, MON, TODAY))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> dailySummaryService.recompute(null, MON, TODAY.plusDays(5)))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    @DisplayName("recompute - 400: more than 366 days; exactly 366 days is allowed")
    void recompute_tooLong_throws() {
        assertThatThrownBy(() -> dailySummaryService.recompute(null, MON.minusDays(366), MON))
                .isInstanceOf(InvalidRequestException.class);
        assertThat(dailySummaryService.recompute(null, MON.minusDays(365), MON).processedUsers()).isZero();
    }

    @Test
    @DisplayName("recompute - 404: unknown user")
    void recompute_unknownUser_throws() {
        assertThatThrownBy(() -> dailySummaryService.recompute(999999L, THU, MON))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ========== HR edits of attendance refresh the summary ==========

    @Test
    @DisplayName("HR creates attendance for a past day: that day's summary is computed")
    void hrCreatePastAttendance_summaryComputed() {
        User user = saveUser("hank@example.com");

        attendanceService.create(new CreateAttendanceRequest(
                user.getId(), MON, LocalTime.of(9, 0), LocalTime.of(18, 0), null));

        AttendanceDailySummary row = summariesOf(user, MON, MON).get(MON);
        assertThat(row.getWorkedHours()).isEqualTo(8.0);
        assertThat(row.getUnpaidLeaveHours()).isZero();
    }

    @Test
    @DisplayName("HR updates a past attendance: the summary changes. HR deletes it: the day becomes absent")
    void hrUpdateAndDeletePastAttendance_summaryFollows() {
        User user = saveUser("ivy@example.com");
        var created = attendanceService.create(new CreateAttendanceRequest(
                user.getId(), MON, LocalTime.of(9, 0), LocalTime.of(18, 0), null));

        attendanceService.update(new UpdateAttendanceRequest(
                created.id(), LocalTime.of(10, 0), LocalTime.of(18, 0), null));
        assertThat(summariesOf(user, MON, MON).get(MON).getWorkedHours()).isEqualTo(7.0);
        assertThat(summariesOf(user, MON, MON).get(MON).isLate()).isTrue();

        attendanceService.delete(created.id());
        AttendanceDailySummary row = summariesOf(user, MON, MON).get(MON);
        assertThat(row.getWorkedHours()).isZero();
        assertThat(row.getUnpaidLeaveHours()).isEqualTo(8.0);
    }

    @Test
    @DisplayName("HR creates attendance for today: no summary yet (the end-of-day job does it)")
    void hrCreateTodayAttendance_noSummary() {
        User user = saveUser("jack@example.com");

        attendanceService.create(new CreateAttendanceRequest(
                user.getId(), TODAY, LocalTime.of(9, 0), LocalTime.of(18, 0), null));

        assertThat(summaryRepository.count()).isZero();
    }

    // ========== recomputePast (leave ledger, phase 4) ==========

    @Test
    @DisplayName("recomputePast - the end is cut to yesterday: today and later get no summary")
    void recomputePast_wholeYear_stopsAtYesterday() {
        User user = saveUser("kim@example.com");

        recomputeService.recomputePast(user.getId(), LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 31));

        Map<LocalDate, AttendanceDailySummary> rows = summariesOf(user, LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31));
        // 12-07 to 12-14 = 8 days (weekend rows included), nothing for 12-15 and later
        assertThat(rows).hasSize(8);
        assertThat(rows).containsKey(MON).doesNotContainKey(TODAY);
    }

    @Test
    @DisplayName("recomputePast - a range that starts today or later does nothing")
    void recomputePast_futureRange_doesNothing() {
        User user = saveUser("leo@example.com");

        recomputeService.recomputePast(user.getId(), TODAY, LocalDate.of(2026, 12, 31));

        assertThat(summaryRepository.count()).isZero();
    }

    @Test
    @DisplayName("paidLeaveHours - sums one calendar year only")
    void paidLeaveHours_sumsOneYear() {
        User user = saveUser("mia@example.com");
        saveSummaryWithPaidLeave(user, LocalDate.of(2025, 12, 31), 8);
        saveSummaryWithPaidLeave(user, LocalDate.of(2026, 1, 5), 4);
        saveSummaryWithPaidLeave(user, LocalDate.of(2026, 12, 10), 2.5);
        saveSummaryWithPaidLeave(user, LocalDate.of(2027, 1, 4), 8);

        assertThat(leaveUsageProvider.paidLeaveHours(user.getId(), 2026)).isEqualTo(6.5);
        assertThat(leaveUsageProvider.paidLeaveHours(user.getId(), 2030)).isZero();
    }

    private void saveSummaryWithPaidLeave(User user, LocalDate day, double paidLeave) {
        AttendanceDailySummary summary = new AttendanceDailySummary();
        summary.setUser(user);
        summary.setWorkDate(day);
        summary.apply(DayTypeEnum.WORKDAY,
                new DailySummaryResult(0, 0, paidLeave, 0, false, false, false), java.time.Instant.now());
        summaryRepository.save(summary);
    }
}
