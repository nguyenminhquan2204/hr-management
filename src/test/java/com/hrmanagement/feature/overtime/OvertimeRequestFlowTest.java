package com.hrmanagement.feature.overtime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.feature.role.Role;
import com.hrmanagement.feature.role.RoleRepository;
import com.hrmanagement.feature.statistic.StatisticService;
import com.hrmanagement.feature.statistic.summary.AttendanceDailySummary;
import com.hrmanagement.feature.statistic.summary.AttendanceDailySummaryRepository;
import com.hrmanagement.feature.statistic.summary.DailySummaryService;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Approve, reject and cancel against MySQL, with a fixed clock: "now" is Tuesday 2026-12-15 16:00 UTC,
 * so Mon 12-14 is the last past day. Sat 12-12 is a past weekend day, Tue 12-15 is today.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(OvertimeRequestFlowTest.FixedClockConfig.class)
class OvertimeRequestFlowTest {

    private static final String BASE = "/api/v1/overtime-requests";
    private static final LocalDate SAT = LocalDate.of(2026, 12, 12);
    private static final LocalDate MON = LocalDate.of(2026, 12, 14);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-15T16:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private AttendanceDailySummaryRepository summaryRepository;
    @Autowired
    private DailySummaryService dailySummaryService;
    @Autowired
    private StatisticService statisticService;
    @Autowired
    private TestDataFactory testDataFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        testDataFactory.deleteAllData();
        testDataFactory.seedPermissions("OVERTIME_REQUEST", BASE, "POST");
        for (String action : List.of("cancel", "approve", "reject")) {
            testDataFactory.seedPermissions("OVERTIME_REQUEST", BASE + "/{id}/" + action, "PUT");
        }
    }

    @AfterEach
    void cleanUp() {
        testDataFactory.cleanup();
    }

    // ========== helpers ==========

    private User saveUser(String email, String... roleNames) {
        User user = new User();
        user.setEmail(email);
        user.setName(email);
        user.setRoles(java.util.Arrays.stream(roleNames).map(this::role).toList());
        User saved = userRepository.save(user);
        // Old enough to have summaries for the whole test range
        jdbcTemplate.update("UPDATE users SET created_at = ? WHERE id = ?", "2026-01-01 12:00:00", saved.getId());
        return saved;
    }

    private Role role(String name) {
        return roleRepository.findByName(name).orElseGet(() -> {
            Role role = new Role();
            role.setName(name);
            return roleRepository.save(role);
        });
    }

    private RequestPostProcessor jwtOf(User user) {
        return jwt().jwt(j -> j.subject(user.getEmail()).claim("userId", user.getId())
                .claim("roles", List.of("ROLE_TEST_ROLE")));
    }

    private long createRequest(User user, LocalDate date, String start, String end) throws Exception {
        String body = """
                {"workDate":"%s","startTime":"%s","endTime":"%s"}
                """.formatted(date, start, end);
        String response = mockMvc.perform(post(BASE).with(jwtOf(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(response.replaceAll(".*\"data\":\\{\"id\":(\\d+).*", "$1"));
    }

    private void act(User actor, long id, String action, int expectedStatus) throws Exception {
        mockMvc.perform(put(BASE + "/{id}/" + action, id).with(jwtOf(actor)))
                .andExpect(status().is(expectedStatus));
    }

    private Map<LocalDate, AttendanceDailySummary> rows(User user) {
        return summaryRepository.findByUserIdInAndWorkDateBetween(List.of(user.getId()), SAT, MON).stream()
                .collect(Collectors.toMap(AttendanceDailySummary::getWorkDate, Function.identity()));
    }

    // ========== approve and cancel ==========

    @Test
    @DisplayName("approve: overtime of a past weekend day and a past workday reaches the summary and the statistics")
    void approve_pastDays_updatesSummaryAndStatistics() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        dailySummaryService.recompute(employee.getId(), SAT, MON);
        assertThat(rows(employee).get(SAT).getOvertimeHours()).isZero();

        long weekend = createRequest(employee, SAT, "08:00", "12:00");
        long workday = createRequest(employee, MON, "18:00", "20:30");
        assertThat(rows(employee).get(SAT).getOvertimeHours()).isZero(); // PENDING changes nothing
        act(hr, weekend, "approve", 200);
        mockMvc.perform(put(BASE + "/{id}/approve", workday).with(jwtOf(hr)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("APPROVED")))
                .andExpect(jsonPath("$.data.decidedBy", is(hr.getId().intValue())));

        Map<LocalDate, AttendanceDailySummary> rows = rows(employee);
        assertThat(rows.get(SAT).getOvertimeHours()).isEqualTo(4.0);
        assertThat(rows.get(MON).getOvertimeHours()).isEqualTo(2.5);
        assertThat(statisticService.getUserStatistics(employee.getId(), YearMonth.of(2026, 12)).overtimeHours())
                .isEqualTo(6.5);
    }

    @Test
    @DisplayName("approve: two approved requests on the same day are added up")
    void approve_twoRequestsSameDay_addUp() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        dailySummaryService.recompute(employee.getId(), SAT, MON);

        act(hr, createRequest(employee, SAT, "08:00", "10:00"), "approve", 200);
        act(hr, createRequest(employee, SAT, "13:00", "14:30"), "approve", 200);

        assertThat(rows(employee).get(SAT).getOvertimeHours()).isEqualTo(3.5);
    }

    @Test
    @DisplayName("cancel an APPROVED request: the overtime is taken away again")
    void cancel_approved_removesOvertime() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        dailySummaryService.recompute(employee.getId(), SAT, MON);
        long id = createRequest(employee, SAT, "08:00", "12:00");
        act(hr, id, "approve", 200);
        assertThat(rows(employee).get(SAT).getOvertimeHours()).isEqualTo(4.0);

        act(employee, id, "cancel", 200);

        assertThat(rows(employee).get(SAT).getOvertimeHours()).isZero();
        act(employee, id, "cancel", 409); // already CANCELLED
    }

    @Test
    @DisplayName("approve for today: no recompute (the end-of-day job does it), the request is APPROVED")
    void approve_today_noRecompute() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");

        act(hr, createRequest(employee, TODAY, "18:00", "20:00"), "approve", 200);

        assertThat(summaryRepository.findByUserIdInAndWorkDateBetween(List.of(employee.getId()), TODAY, TODAY))
                .isEmpty();
    }

    // ========== reject and rules ==========

    @Test
    @DisplayName("reject: status REJECTED, no overtime; deciding again is 409")
    void reject_noOvertime() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        dailySummaryService.recompute(employee.getId(), SAT, MON);
        long id = createRequest(employee, SAT, "08:00", "12:00");

        mockMvc.perform(put(BASE + "/{id}/reject", id).with(jwtOf(hr)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("REJECTED")));

        assertThat(rows(employee).get(SAT).getOvertimeHours()).isZero();
        act(hr, id, "approve", 409);
    }

    @Test
    @DisplayName("approval rules: self 400, employee 403, HR request needs SUPER_ADMIN, unknown id 404")
    void approvalRules() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User other = saveUser("other@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        User hr2 = saveUser("hr2@example.com", "HR");
        User admin = saveUser("admin@example.com", "SUPER_ADMIN");

        long own = createRequest(hr, SAT, "08:00", "12:00");
        act(hr, own, "approve", 400);        // nobody decides their own request
        act(hr2, own, "approve", 403);       // HR request: SUPER_ADMIN only
        act(admin, own, "approve", 200);

        long byEmployee = createRequest(employee, SAT, "08:00", "12:00");
        act(other, byEmployee, "approve", 403); // an employee cannot decide
        act(other, byEmployee, "cancel", 403);  // nor cancel the request of someone else
        act(admin, 999999L, "approve", 404);
    }

    @Test
    @DisplayName("the end-of-day job and recompute pick up approved overtime of a weekend")
    void recompute_picksUpApprovedOvertime() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        act(hr, createRequest(employee, SAT, "09:00", "11:00"), "approve", 200);
        summaryRepository.deleteAll();

        dailySummaryService.recompute(employee.getId(), SAT, MON);

        assertThat(rows(employee).get(SAT).getOvertimeHours()).isEqualTo(2.0);
    }
}
