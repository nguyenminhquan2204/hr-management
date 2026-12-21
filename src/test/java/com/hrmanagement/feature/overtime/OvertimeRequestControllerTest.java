package com.hrmanagement.feature.overtime;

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

/** Create and list of overtime requests against MySQL. Mon 2026-12-14 is a working day, Sat 12-19 is a weekend. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OvertimeRequestControllerTest {

    private static final String BASE = "/api/v1/overtime-requests";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TestDataFactory testDataFactory;

    @BeforeEach
    void setUp() {
        testDataFactory.deleteAllData();
        testDataFactory.seedPermissions("OVERTIME_REQUEST", BASE, "POST", "GET");
        testDataFactory.seedPermissions("OVERTIME_REQUEST", BASE + "/me", "GET");
        testDataFactory.seedPermissions("OVERTIME_REQUEST", BASE + "/{id}/cancel", "PUT");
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

    private String body(String date, String start, String end) {
        return """
                {"workDate":"%s","startTime":"%s","endTime":"%s","reason":"Release"}
                """.formatted(date, start, end);
    }

    private void create(User user, String json, int expectedStatus) throws Exception {
        mockMvc.perform(post(BASE).with(jwtOf(user)).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().is(expectedStatus));
    }

    // ========== POST ==========

    @Test
    @DisplayName("POST - 201: request after the shift is saved as PENDING for the caller, with its hours")
    void create_afterShift_returns201Pending() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(post(BASE).with(jwtOf(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(body("2026-12-14", "18:00", "20:30")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status", is("PENDING")))
                .andExpect(jsonPath("$.data.userId", is(user.getId().intValue())))
                .andExpect(jsonPath("$.data.workDate", is("2026-12-14")))
                .andExpect(jsonPath("$.data.hours", is(2.5)));
    }

    @Test
    @DisplayName("POST - 201: weekend any time, and a day already past")
    void create_weekendAndPastDay_returns201() throws Exception {
        User user = saveUser("a@example.com");

        create(user, body("2026-12-19", "08:00", "12:00"), 201);
        create(user, body("2020-03-02", "19:00", "21:00"), 201);
    }

    @Test
    @DisplayName("POST - 400: missing fields")
    void create_missingFields_returns400() throws Exception {
        User user = saveUser("a@example.com");

        create(user, "{}", 400);
        create(user, """
                {"workDate":"2026-12-14","startTime":"18:00"}
                """, 400);
    }

    @Test
    @DisplayName("POST - 400: starts before the end of the shift on a working day, bad order, bad step")
    void create_invalidTimes_returns400() throws Exception {
        User user = saveUser("a@example.com");

        create(user, body("2026-12-14", "17:00", "20:00"), 400);
        create(user, body("2026-12-19", "12:00", "10:00"), 400);
        create(user, body("2026-12-19", "10:10", "12:00"), 400);
    }

    @Test
    @DisplayName("POST - 409: overlap with a PENDING request of the same user, free for another user")
    void create_overlap_returns409() throws Exception {
        User alice = saveUser("a@example.com");
        create(alice, body("2026-12-14", "18:00", "20:00"), 201);

        create(alice, body("2026-12-14", "19:00", "21:00"), 409);
        create(alice, body("2026-12-14", "20:00", "21:00"), 201); // touching ends
        create(saveUser("b@example.com"), body("2026-12-14", "19:00", "21:00"), 201);
    }

    // ========== GET ==========

    @Test
    @DisplayName("GET /me - 200: only the caller's requests, status filter works")
    void getMine_returnsOnlyOwn() throws Exception {
        User alice = saveUser("a@example.com");
        User bob = saveUser("b@example.com");
        create(alice, body("2026-12-14", "18:00", "19:00"), 201);
        create(alice, body("2026-12-15", "18:00", "19:00"), 201);
        create(bob, body("2026-12-14", "18:00", "19:00"), 201);

        mockMvc.perform(get(BASE + "/me").with(jwtOf(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.meta.total", is(2)))
                .andExpect(jsonPath("$.data.result", hasSize(2)))
                .andExpect(jsonPath("$.data.result[0].userId", is(alice.getId().intValue())));
        mockMvc.perform(get(BASE + "/me").param("status", "APPROVED").with(jwtOf(alice)))
                .andExpect(jsonPath("$.data.meta.total", is(0)));
    }

    @Test
    @DisplayName("GET - 200: all requests, filtered by user and month; bad month is 400")
    void getAll_filters() throws Exception {
        User alice = saveUser("a@example.com");
        User bob = saveUser("b@example.com");
        create(alice, body("2026-12-14", "18:00", "19:00"), 201);
        create(alice, body("2027-01-04", "18:00", "19:00"), 201);
        create(bob, body("2026-12-15", "18:00", "19:00"), 201);

        mockMvc.perform(get(BASE).with(jwtOf(alice))).andExpect(jsonPath("$.data.meta.total", is(3)));
        mockMvc.perform(get(BASE).param("userId", alice.getId().toString()).with(jwtOf(alice)))
                .andExpect(jsonPath("$.data.meta.total", is(2)));
        mockMvc.perform(get(BASE).param("month", "2026-12").with(jwtOf(alice)))
                .andExpect(jsonPath("$.data.meta.total", is(2)));
        mockMvc.perform(get(BASE).param("month", "12-2026").with(jwtOf(alice)))
                .andExpect(status().isBadRequest());
    }

    // ========== 401 and 403 ==========

    @Test
    @DisplayName("401 without a token, 403 without the permission")
    void unauthorized_and_forbidden() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content(body("2026-12-14", "18:00", "19:00")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(BASE + "/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithoutPermission())
                        .contentType(MediaType.APPLICATION_JSON).content(body("2026-12-14", "18:00", "19:00")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(BASE + "/1/cancel").with(testDataFactory.jwtWithoutPermission()))
                .andExpect(status().isForbidden());
    }
}
