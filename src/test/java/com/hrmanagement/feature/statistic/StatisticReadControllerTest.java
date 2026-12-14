package com.hrmanagement.feature.statistic;

import com.hrmanagement.feature.statistic.summary.AttendanceDailySummary;
import com.hrmanagement.feature.statistic.summary.AttendanceDailySummaryRepository;
import com.hrmanagement.feature.statistic.summary.DailySummaryResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.util.constant.DayTypeEnum;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Read endpoints of phase 3: /me and /users/{userId}. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StatisticReadControllerTest {

    private static final String BASE = "/api/v1/statistics/attendance";
    private static final String ME = BASE + "/me";
    private static final String USERS = BASE + "/users/{userId}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private AttendanceDailySummaryRepository summaryRepository;
    @Autowired
    private TestDataFactory testDataFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        testDataFactory.deleteAllData();
        jdbcTemplate.update("DELETE FROM attendance_daily_summaries");
        testDataFactory.seedPermissions("STATISTIC", ME, "GET");
        testDataFactory.seedPermissions("STATISTIC", USERS, "GET");
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM attendance_daily_summaries");
        testDataFactory.cleanup();
    }

    private User saveUser(String email) {
        User user = new User();
        user.setEmail(email);
        return userRepository.save(user);
    }

    private void saveSummary(User user, LocalDate day, double worked, double unpaid,
            boolean late, boolean earlyLeave, boolean incomplete) {
        AttendanceDailySummary summary = new AttendanceDailySummary();
        summary.setUser(user);
        summary.setWorkDate(day);
        summary.apply(DayTypeEnum.WORKDAY,
                new DailySummaryResult(worked, 0, 0, unpaid, late, earlyLeave, incomplete), Instant.now());
        summaryRepository.save(summary);
    }

    /** JWT of the given user id with the test role (the role name is fixed in TestDataFactory). */
    private RequestPostProcessor jwtOf(User user) {
        return jwt().jwt(j -> j.subject(user.getEmail())
                .claim("userId", user.getId())
                .claim("roles", List.of("ROLE_TEST_ROLE")));
    }

    // ========== /users/{userId} ==========

    @Test
    @DisplayName("GET /users/{id} - 200: sums one month, other months and users are ignored")
    void getByUser_returnsMonthlyTotals() throws Exception {
        User user = saveUser("a@example.com");
        User other = saveUser("b@example.com");
        saveSummary(user, LocalDate.of(2026, 11, 30), 8, 0, false, false, false); // month before
        saveSummary(user, LocalDate.of(2026, 12, 1), 8, 0, false, false, false);
        saveSummary(user, LocalDate.of(2026, 12, 2), 7, 1, true, false, false);
        saveSummary(user, LocalDate.of(2026, 12, 3), 6.5, 1.5, false, true, false);
        saveSummary(user, LocalDate.of(2026, 12, 31), 0, 8, false, false, true); // last day of month
        saveSummary(user, LocalDate.of(2027, 1, 1), 8, 0, false, false, false); // month after
        saveSummary(other, LocalDate.of(2026, 12, 2), 8, 0, false, false, false);

        mockMvc.perform(get(USERS, user.getId()).param("month", "2026-12")
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId", is(user.getId().intValue())))
                .andExpect(jsonPath("$.data.month", is("2026-12")))
                .andExpect(jsonPath("$.data.year", is(2026)))
                .andExpect(jsonPath("$.data.asOfDate", is("2026-12-31")))
                .andExpect(jsonPath("$.data.workedHours", is(21.5)))
                .andExpect(jsonPath("$.data.unpaidLeaveHours", is(10.5)))
                .andExpect(jsonPath("$.data.lateCount", is(1)))
                .andExpect(jsonPath("$.data.earlyLeaveCount", is(1)))
                .andExpect(jsonPath("$.data.incompleteDays", is(1)))
                // Phases 5 and 6 are not built: null, not 0. Phase 4 gives the default annual leave (96 h)
                .andExpect(jsonPath("$.data.overtimeHours", nullValue()))
                .andExpect(jsonPath("$.data.paidLeaveHours", nullValue()))
                .andExpect(jsonPath("$.data.remainingLeaveHours", is(96.0)))
                .andExpect(jsonPath("$.data.leaveRequestCount", nullValue()));
    }

    @Test
    @DisplayName("GET /users/{id} - 200: month without data gives zeros and null asOfDate")
    void getByUser_emptyMonth_returnsZeros() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(get(USERS, user.getId()).param("month", "2026-12")
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.asOfDate", nullValue()))
                .andExpect(jsonPath("$.data.workedHours", is(0.0)))
                .andExpect(jsonPath("$.data.unpaidLeaveHours", is(0.0)))
                .andExpect(jsonPath("$.data.lateCount", is(0)))
                .andExpect(jsonPath("$.data.earlyLeaveCount", is(0)))
                .andExpect(jsonPath("$.data.incompleteDays", is(0)));
    }

    @Test
    @DisplayName("GET /users/{id} - 200: no month means the current month")
    void getByUser_defaultMonth_isCurrentMonth() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(get(USERS, user.getId()).with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.month", is(YearMonth.now().toString())));
    }

    @Test
    @DisplayName("GET /users/{id} - 400: bad month format")
    void getByUser_badMonth_returns400() throws Exception {
        User user = saveUser("a@example.com");

        for (String bad : List.of("2026-13", "12/2026", "abc", "2026-1")) {
            mockMvc.perform(get(USERS, user.getId()).param("month", bad)
                            .with(testDataFactory.jwtWithPermission()))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @DisplayName("GET /users/{id} - 404: unknown user")
    void getByUser_unknownUser_returns404() throws Exception {
        mockMvc.perform(get(USERS, 999999L).param("month", "2026-12")
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /users/{id} - 401: no token")
    void getByUser_noToken_returns401() throws Exception {
        mockMvc.perform(get(USERS, 1L)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /users/{id} - 403: no permission")
    void getByUser_noPermission_returns403() throws Exception {
        mockMvc.perform(get(USERS, 1L).with(testDataFactory.jwtWithoutPermission()))
                .andExpect(status().isForbidden());
    }

    // ========== /me ==========

    @Test
    @DisplayName("GET /me - 200: returns only the caller's data")
    void getMe_returnsOnlyOwnData() throws Exception {
        User me = saveUser("me@example.com");
        User other = saveUser("other@example.com");
        saveSummary(me, LocalDate.of(2026, 12, 2), 8, 0, false, false, false);
        saveSummary(other, LocalDate.of(2026, 12, 2), 5, 3, true, true, true);

        mockMvc.perform(get(ME).param("month", "2026-12").with(jwtOf(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId", is(me.getId().intValue())))
                .andExpect(jsonPath("$.data.workedHours", is(8.0)))
                .andExpect(jsonPath("$.data.lateCount", is(0)));
    }

    @Test
    @DisplayName("GET /me - 200: a userId sent by the client is ignored")
    void getMe_ignoresClientUserId() throws Exception {
        User me = saveUser("me@example.com");
        User other = saveUser("other@example.com");
        saveSummary(other, LocalDate.of(2026, 12, 2), 5, 3, true, true, true);

        mockMvc.perform(get(ME).param("month", "2026-12").param("userId", other.getId().toString())
                        .with(jwtOf(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId", is(me.getId().intValue())))
                .andExpect(jsonPath("$.data.workedHours", is(0.0)));
    }

    @Test
    @DisplayName("GET /me - 400: bad month format")
    void getMe_badMonth_returns400() throws Exception {
        User me = saveUser("me@example.com");

        mockMvc.perform(get(ME).param("month", "2026/12").with(jwtOf(me)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /me - 401: no token")
    void getMe_noToken_returns401() throws Exception {
        mockMvc.perform(get(ME)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /me - 403: no permission")
    void getMe_noPermission_returns403() throws Exception {
        mockMvc.perform(get(ME).with(testDataFactory.jwtWithoutPermission()))
                .andExpect(status().isForbidden());
    }
}
