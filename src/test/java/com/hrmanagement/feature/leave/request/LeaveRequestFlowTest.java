package com.hrmanagement.feature.leave.request;

import com.hrmanagement.feature.leave.balance.LeaveBalanceService;
import com.hrmanagement.feature.leave.entitlement.LeaveEntitlement;
import com.hrmanagement.feature.leave.entitlement.LeaveEntitlementRepository;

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
import com.hrmanagement.feature.statistic.dto.AttendanceStatisticsResponse;
import com.hrmanagement.feature.statistic.StatisticService;
import com.hrmanagement.feature.statistic.summary.AttendanceDailySummary;
import com.hrmanagement.feature.statistic.summary.AttendanceDailySummaryRepository;
import com.hrmanagement.feature.statistic.summary.DailySummaryService;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.util.constant.LeaveEntitlementKindEnum;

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
 * so Mon 12-14 is the last past day. Mon 12-07 to Fri 12-11 are past working days.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(LeaveRequestFlowTest.FixedClockConfig.class)
class LeaveRequestFlowTest {

    private static final String BASE = "/api/v1/leave-requests";
    private static final LocalDate MON = LocalDate.of(2026, 12, 7);
    private static final LocalDate WED = LocalDate.of(2026, 12, 9);
    private static final LocalDate MON_LAST = LocalDate.of(2026, 12, 14);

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
    private LeaveEntitlementRepository entitlementRepository;
    @Autowired
    private AttendanceDailySummaryRepository summaryRepository;
    @Autowired
    private DailySummaryService dailySummaryService;
    @Autowired
    private LeaveBalanceService leaveBalanceService;
    @Autowired
    private StatisticService statisticService;
    @Autowired
    private TestDataFactory testDataFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        testDataFactory.deleteAllData();
        testDataFactory.seedPermissions("LEAVE_REQUEST", BASE, "POST");
        for (String action : List.of("cancel", "approve", "reject")) {
            testDataFactory.seedPermissions("LEAVE_REQUEST", BASE + "/{id}/" + action, "PUT");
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

    /** Creates a request for the user and returns its id. */
    private long createRequest(User user, String type, LocalDate from, LocalDate to) throws Exception {
        String body = """
                {"type":"%s","durationType":"FULL_DAY","fromDate":"%s","toDate":"%s"}
                """.formatted(type, from, to);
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

    /** Writes the "nothing approved yet" numbers for the past days: every working day is 8 unpaid. */
    private void computeBaseline(User user) {
        dailySummaryService.recompute(user.getId(), MON, MON_LAST);
    }

    private Map<LocalDate, AttendanceDailySummary> rows(User user) {
        return summaryRepository.findByUserIdInAndWorkDateBetween(List.of(user.getId()), MON, MON_LAST).stream()
                .collect(Collectors.toMap(AttendanceDailySummary::getWorkDate, Function.identity()));
    }

    private void grant(User user, double hours) {
        LeaveEntitlement line = new LeaveEntitlement();
        line.setUser(user);
        line.setLeaveYear(2026);
        line.setKind(LeaveEntitlementKindEnum.GRANT);
        line.setHours(hours);
        entitlementRepository.save(line);
    }

    // ========== approve: recompute ==========

    @Test
    @DisplayName("approve a PAID request for past days: the old numbers change to paid leave, the balance drops")
    void approve_pastPaid_changesOldNumbers() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        computeBaseline(employee);
        assertThat(rows(employee).get(MON).getUnpaidLeaveHours()).isEqualTo(8.0);

        long id = createRequest(employee, "PAID", MON, MON.plusDays(1));
        assertThat(rows(employee).get(MON).getPaidLeaveHours()).isZero(); // PENDING changes nothing
        mockMvc.perform(put(BASE + "/{id}/approve", id).with(jwtOf(hr)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("APPROVED")))
                .andExpect(jsonPath("$.data.decidedBy", is(hr.getId().intValue())));

        Map<LocalDate, AttendanceDailySummary> rows = rows(employee);
        assertThat(rows.get(MON).getPaidLeaveHours()).isEqualTo(8.0);
        assertThat(rows.get(MON).getUnpaidLeaveHours()).isZero();
        assertThat(rows.get(MON.plusDays(1)).getPaidLeaveHours()).isEqualTo(8.0);
        assertThat(rows.get(WED).getPaidLeaveHours()).isZero();
        assertThat(rows.get(WED).getUnpaidLeaveHours()).isEqualTo(8.0);
        assertThat(leaveBalanceService.getBalance(employee.getId(), 2026).remainingHours()).isEqualTo(80.0);
    }

    @Test
    @DisplayName("cancel an APPROVED request: the numbers go back and the balance is given back")
    void cancel_approved_restoresNumbers() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        computeBaseline(employee);
        long id = createRequest(employee, "PAID", MON, MON);
        act(hr, id, "approve", 200);
        assertThat(rows(employee).get(MON).getPaidLeaveHours()).isEqualTo(8.0);

        mockMvc.perform(put(BASE + "/{id}/cancel", id).with(jwtOf(employee)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("CANCELLED")));

        assertThat(rows(employee).get(MON).getPaidLeaveHours()).isZero();
        assertThat(rows(employee).get(MON).getUnpaidLeaveHours()).isEqualTo(8.0);
        assertThat(leaveBalanceService.getBalance(employee.getId(), 2026).remainingHours()).isEqualTo(96.0);
    }

    @Test
    @DisplayName("reject: status REJECTED and no number changes")
    void reject_changesNoNumber() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        computeBaseline(employee);
        long id = createRequest(employee, "PAID", MON, MON);

        mockMvc.perform(put(BASE + "/{id}/reject", id).with(jwtOf(hr)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("REJECTED")));

        assertThat(rows(employee).get(MON).getPaidLeaveHours()).isZero();
        assertThat(rows(employee).get(MON).getUnpaidLeaveHours()).isEqualTo(8.0);
    }

    @Test
    @DisplayName("balance runs out inside a request: first day takes what is left, the rest is unpaid")
    void approve_balanceRunsOut_oldestDayFirst() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        grant(employee, 12);
        computeBaseline(employee);
        long id = createRequest(employee, "PAID", MON, MON.plusDays(1));

        act(hr, id, "approve", 200);

        Map<LocalDate, AttendanceDailySummary> rows = rows(employee);
        assertThat(rows.get(MON).getPaidLeaveHours()).isEqualTo(8.0);
        assertThat(rows.get(MON.plusDays(1)).getPaidLeaveHours()).isEqualTo(4.0);
        assertThat(rows.get(MON.plusDays(1)).getUnpaidLeaveHours()).isEqualTo(4.0);
        assertThat(leaveBalanceService.getBalance(employee.getId(), 2026).remainingHours()).isZero();
    }

    @Test
    @DisplayName("approving an EARLIER request takes the balance away from a later one (date order)")
    void approve_earlierRequest_shiftsLaterOne() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        grant(employee, 8);
        computeBaseline(employee);
        long later = createRequest(employee, "PAID", WED, WED);
        act(hr, later, "approve", 200);
        assertThat(rows(employee).get(WED).getPaidLeaveHours()).isEqualTo(8.0);

        long earlier = createRequest(employee, "PAID", MON, MON);
        act(hr, earlier, "approve", 200);

        Map<LocalDate, AttendanceDailySummary> rows = rows(employee);
        assertThat(rows.get(MON).getPaidLeaveHours()).isEqualTo(8.0);
        assertThat(rows.get(WED).getPaidLeaveHours()).isZero();
        assertThat(rows.get(WED).getUnpaidLeaveHours()).isEqualTo(8.0);
    }

    @Test
    @DisplayName("UNPAID request is unpaid leave and leaves the balance alone")
    void approve_unpaid_keepsBalance() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        computeBaseline(employee);
        long id = createRequest(employee, "UNPAID", MON, MON);

        act(hr, id, "approve", 200);

        assertThat(rows(employee).get(MON).getPaidLeaveHours()).isZero();
        assertThat(rows(employee).get(MON).getUnpaidLeaveHours()).isEqualTo(8.0);
        assertThat(leaveBalanceService.getBalance(employee.getId(), 2026).remainingHours()).isEqualTo(96.0);
    }

    @Test
    @DisplayName("approve a request for a future day: no error and no summary row yet")
    void approve_futureDay_noRows() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        long id = createRequest(employee, "PAID", LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 22));

        act(hr, id, "approve", 200);

        assertThat(summaryRepository.findByUserIdInAndWorkDateBetween(
                List.of(employee.getId()), LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 31))).isEmpty();
    }

    @Test
    @DisplayName("statistics: paidLeaveHours of the month and leaveRequestCount (APPROVED, by creation month)")
    void statistics_showPaidLeaveAndCount() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        computeBaseline(employee);
        long approved = createRequest(employee, "PAID", MON, MON.plusDays(1));
        long pending = createRequest(employee, "PAID", WED, WED);
        act(hr, approved, "approve", 200);
        jdbcTemplate.update("UPDATE leave_requests SET created_at = ?", "2026-12-10 12:00:00");

        AttendanceStatisticsResponse december = statisticService.getUserStatistics(employee.getId(), YearMonth.of(2026, 12));
        AttendanceStatisticsResponse november = statisticService.getUserStatistics(employee.getId(), YearMonth.of(2026, 11));

        assertThat(pending).isPositive();
        assertThat(december.paidLeaveHours()).isEqualTo(16.0);
        assertThat(december.leaveRequestCount()).isEqualTo(1);
        assertThat(december.remainingLeaveHours()).isEqualTo(80.0);
        assertThat(november.leaveRequestCount()).isZero();
        assertThat(november.paidLeaveHours()).isZero();
    }

    // ========== who decides ==========

    @Test
    @DisplayName("nobody approves their own request: 400")
    void approve_ownRequest_returns400() throws Exception {
        User admin = saveUser("admin@example.com", "SUPER_ADMIN");
        long id = createRequest(admin, "PAID", MON, MON);

        act(admin, id, "approve", 400);
        act(admin, id, "reject", 400);
    }

    @Test
    @DisplayName("an employee cannot decide a request: 403 from the service rule")
    void approve_byEmployee_returns403() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User colleague = saveUser("col@example.com", "USER");
        long id = createRequest(employee, "PAID", MON, MON);

        act(colleague, id, "approve", 403);
    }

    @Test
    @DisplayName("the request of an HR is refused to another HR (403), accepted from a SUPER_ADMIN")
    void approve_hrRequest_needsSuperAdmin() throws Exception {
        User hr = saveUser("hr@example.com", "HR");
        User otherHr = saveUser("hr2@example.com", "HR");
        User admin = saveUser("admin@example.com", "SUPER_ADMIN");
        long id = createRequest(hr, "PAID", MON, MON);

        act(otherHr, id, "approve", 403);
        act(admin, id, "approve", 200);
    }

    @Test
    @DisplayName("a MANAGER can decide an employee's request")
    void approve_byManager_returns200() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User manager = saveUser("mgr@example.com", "MANAGER");
        long id = createRequest(employee, "UNPAID", WED, WED);

        act(manager, id, "approve", 200);
    }

    // ========== states ==========

    @Test
    @DisplayName("a request that is not PENDING cannot be approved or rejected again: 409")
    void decide_twice_returns409() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        long id = createRequest(employee, "PAID", MON, MON);
        act(hr, id, "approve", 200);

        act(hr, id, "approve", 409);
        act(hr, id, "reject", 409);
    }

    @Test
    @DisplayName("a REJECTED or CANCELLED request cannot be cancelled: 409. Unknown id: 404")
    void cancel_wrongState_returns409() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        long rejected = createRequest(employee, "PAID", MON, MON);
        act(hr, rejected, "reject", 200);
        long cancelled = createRequest(employee, "PAID", WED, WED);
        act(employee, cancelled, "cancel", 200);

        act(employee, rejected, "cancel", 409);
        act(employee, cancelled, "cancel", 409);
        act(employee, 999_999L, "cancel", 404);
        act(hr, 999_999L, "approve", 404);
    }

    @Test
    @DisplayName("cancel: the owner or an allowed approver can, another employee cannot (403)")
    void cancel_whoCan() throws Exception {
        User employee = saveUser("emp@example.com", "USER");
        User colleague = saveUser("col@example.com", "USER");
        User hr = saveUser("hr@example.com", "HR");
        long first = createRequest(employee, "PAID", MON, MON);
        long second = createRequest(employee, "PAID", WED, WED);

        act(colleague, first, "cancel", 403);
        act(hr, first, "cancel", 200);
        act(employee, second, "cancel", 200);
    }
}
