package com.hrmanagement.feature.leave.request;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Create and list of leave requests against MySQL. Dates are fixed: Mon 2026-12-14 is a working day. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LeaveRequestControllerTest {

    private static final String BASE = "/api/v1/leave-requests";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TestDataFactory testDataFactory;

    @BeforeEach
    void setUp() {
        testDataFactory.deleteAllData();
        testDataFactory.seedPermissions("LEAVE_REQUEST", BASE, "POST", "GET");
        testDataFactory.seedPermissions("LEAVE_REQUEST", BASE + "/me", "GET");
        testDataFactory.seedPermissions("LEAVE_REQUEST", BASE + "/{id}/cancel", "PUT");
    }

    @AfterEach
    void cleanUp() {
        testDataFactory.cleanup();
    }

    private User saveUser(String email) {
        User user = new User();
        user.setEmail(email);
        return userRepository.save(user);
    }

    private RequestPostProcessor jwtOf(User user) {
        return jwt().jwt(j -> j.subject(user.getEmail()).claim("userId", user.getId())
                .claim("roles", List.of("ROLE_TEST_ROLE")));
    }

    private String fullDay(String from, String to) {
        return """
                {"type":"PAID","durationType":"FULL_DAY","fromDate":"%s","toDate":"%s","reason":"Trip"}
                """.formatted(from, to);
    }

    private void create(User user, String json, int expectedStatus) throws Exception {
        mockMvc.perform(post(BASE).with(jwtOf(user)).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().is(expectedStatus));
    }

    // ========== POST: happy path ==========

    @Test
    @DisplayName("POST - 201: FULL_DAY request is saved as PENDING for the caller")
    void create_fullDay_returns201Pending() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(post(BASE).with(jwtOf(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(fullDay("2026-12-14", "2026-12-16")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status", is("PENDING")))
                .andExpect(jsonPath("$.data.userId", is(user.getId().intValue())))
                .andExpect(jsonPath("$.data.type", is("PAID")))
                .andExpect(jsonPath("$.data.fromDate", is("2026-12-14")))
                .andExpect(jsonPath("$.data.toDate", is("2026-12-16")));
    }

    @Test
    @DisplayName("POST - 201: HALF_DAY without toDate, and RANGE with times, are accepted")
    void create_halfDayAndRange_return201() throws Exception {
        User user = saveUser("a@example.com");

        create(user, """
                {"type":"UNPAID","durationType":"HALF_DAY","fromDate":"2026-12-14","halfDaySession":"MORNING"}
                """, 201);
        create(user, """
                {"type":"PAID","durationType":"RANGE","fromDate":"2026-12-15","fromTime":"14:00",
                 "toDate":"2026-12-17","toTime":"11:00"}
                """, 201);
    }

    @Test
    @DisplayName("POST - 201: a request for a day that is already past is allowed")
    void create_pastDate_returns201() throws Exception {
        User user = saveUser("a@example.com");

        create(user, fullDay("2020-03-02", "2020-03-02"), 201);
    }

    @Test
    @DisplayName("POST - 201: a morning and an afternoon half day on the same day do not overlap")
    void create_morningAndAfternoon_sameDay_ok() throws Exception {
        User user = saveUser("a@example.com");

        create(user, """
                {"type":"PAID","durationType":"HALF_DAY","fromDate":"2026-12-14","halfDaySession":"MORNING"}
                """, 201);
        create(user, """
                {"type":"PAID","durationType":"HALF_DAY","fromDate":"2026-12-14","halfDaySession":"AFTERNOON"}
                """, 201);
    }

    // ========== POST: validation ==========

    @Test
    @DisplayName("POST - 400: missing type, duration type or fromDate")
    void create_missingFields_returns400() throws Exception {
        User user = saveUser("a@example.com");

        create(user, "{}", 400);
        create(user, """
                {"durationType":"FULL_DAY","fromDate":"2026-12-14"}
                """, 400);
    }

    @Test
    @DisplayName("POST - 400: toDate before fromDate")
    void create_toBeforeFrom_returns400() throws Exception {
        create(saveUser("a@example.com"), fullDay("2026-12-16", "2026-12-14"), 400);
    }

    @Test
    @DisplayName("POST - 400: HALF_DAY needs a session and one day only")
    void create_halfDayInvalid_returns400() throws Exception {
        User user = saveUser("a@example.com");

        create(user, """
                {"type":"PAID","durationType":"HALF_DAY","fromDate":"2026-12-14"}
                """, 400);
        create(user, """
                {"type":"PAID","durationType":"HALF_DAY","fromDate":"2026-12-14","toDate":"2026-12-15",
                 "halfDaySession":"MORNING"}
                """, 400);
    }

    @Test
    @DisplayName("POST - 400: RANGE needs times inside the shift, in steps of 0.5 hour, in order")
    void create_rangeInvalid_returns400() throws Exception {
        User user = saveUser("a@example.com");

        // no times
        create(user, """
                {"type":"PAID","durationType":"RANGE","fromDate":"2026-12-14"}
                """, 400);
        // before the shift start (09:00)
        create(user, """
                {"type":"PAID","durationType":"RANGE","fromDate":"2026-12-14","fromTime":"08:00","toTime":"10:00"}
                """, 400);
        // after the shift end (18:00)
        create(user, """
                {"type":"PAID","durationType":"RANGE","fromDate":"2026-12-14","fromTime":"10:00","toTime":"19:00"}
                """, 400);
        // not a multiple of 30 minutes
        create(user, """
                {"type":"PAID","durationType":"RANGE","fromDate":"2026-12-14","fromTime":"09:15","toTime":"10:00"}
                """, 400);
        // same day, end not after start
        create(user, """
                {"type":"PAID","durationType":"RANGE","fromDate":"2026-12-14","fromTime":"14:00","toTime":"14:00"}
                """, 400);
    }

    @Test
    @DisplayName("POST - 400: a request that only covers a weekend has no working hours")
    void create_weekendOnly_returns400() throws Exception {
        create(saveUser("a@example.com"), fullDay("2026-12-19", "2026-12-20"), 400);
    }

    @Test
    @DisplayName("POST - 400: unknown enum value and a request longer than 366 days")
    void create_badEnumAndTooLong_returns400() throws Exception {
        User user = saveUser("a@example.com");

        create(user, """
                {"type":"SICK","durationType":"FULL_DAY","fromDate":"2026-12-14"}
                """, 400);
        create(user, fullDay("2026-01-01", "2027-12-31"), 400);
    }

    // ========== POST: overlap ==========

    @Test
    @DisplayName("POST - 409: overlap with a PENDING request of the same user")
    void create_overlap_returns409() throws Exception {
        User user = saveUser("a@example.com");
        create(user, fullDay("2026-12-14", "2026-12-16"), 201);

        create(user, fullDay("2026-12-16", "2026-12-17"), 409);
        create(user, """
                {"type":"PAID","durationType":"HALF_DAY","fromDate":"2026-12-15","halfDaySession":"AFTERNOON"}
                """, 409);
    }

    @Test
    @DisplayName("POST - 201: the same days are free for another user")
    void create_sameDaysOtherUser_returns201() throws Exception {
        create(saveUser("a@example.com"), fullDay("2026-12-14", "2026-12-16"), 201);

        create(saveUser("b@example.com"), fullDay("2026-12-14", "2026-12-16"), 201);
    }

    // ========== GET ==========

    @Test
    @DisplayName("GET /me - 200: only the caller's requests, and the status filter works")
    void getMine_returnsOnlyOwn() throws Exception {
        User alice = saveUser("a@example.com");
        User bob = saveUser("b@example.com");
        create(alice, fullDay("2026-12-14", "2026-12-14"), 201);
        create(alice, fullDay("2026-12-15", "2026-12-15"), 201);
        create(bob, fullDay("2026-12-14", "2026-12-14"), 201);

        mockMvc.perform(get(BASE + "/me").with(jwtOf(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.total", is(2)))
                .andExpect(jsonPath("$.data.result", hasSize(2)))
                .andExpect(jsonPath("$.data.result[0].userId", is(alice.getId().intValue())));
        mockMvc.perform(get(BASE + "/me").param("status", "APPROVED").with(jwtOf(alice)))
                .andExpect(jsonPath("$.data.meta.total", is(0)));
    }

    @Test
    @DisplayName("GET - 200: all requests, filtered by user and by month; bad month is 400")
    void getAll_filters() throws Exception {
        User alice = saveUser("a@example.com");
        User bob = saveUser("b@example.com");
        create(alice, fullDay("2026-12-14", "2026-12-14"), 201);
        create(alice, fullDay("2027-01-04", "2027-01-04"), 201);
        create(bob, fullDay("2026-12-15", "2026-12-15"), 201);

        mockMvc.perform(get(BASE).with(jwtOf(alice)))
                .andExpect(jsonPath("$.data.meta.total", is(3)));
        mockMvc.perform(get(BASE).param("userId", alice.getId().toString()).with(jwtOf(alice)))
                .andExpect(jsonPath("$.data.meta.total", is(2)));
        mockMvc.perform(get(BASE).param("month", "2026-12").with(jwtOf(alice)))
                .andExpect(jsonPath("$.data.meta.total", is(2)));
        mockMvc.perform(get(BASE).param("month", "2026-12").param("userId", alice.getId().toString())
                        .with(jwtOf(alice)))
                .andExpect(jsonPath("$.data.meta.total", is(1)));
        mockMvc.perform(get(BASE).param("month", "12-2026").with(jwtOf(alice)))
                .andExpect(status().isBadRequest());
    }

    // ========== 401 and 403 ==========

    @Test
    @DisplayName("401 without a token, 403 without the permission")
    void unauthorized_and_forbidden() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(fullDay("2026-12-14", "2026-12-14")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(BASE + "/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithoutPermission())
                        .contentType(MediaType.APPLICATION_JSON).content(fullDay("2026-12-14", "2026-12-14")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(BASE + "/1/cancel").with(testDataFactory.jwtWithoutPermission()))
                .andExpect(status().isForbidden());
    }
}
