package com.hrmanagement.feature.statistic;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.feature.statistic.dto.RecomputeRequest;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;

import java.time.LocalDate;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StatisticControllerTest {

    private static final String URL = "/api/v1/statistics/attendance/recompute";

    private final LocalDate yesterday = LocalDate.now().minusDays(1);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TestDataFactory testDataFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        testDataFactory.deleteAllData();
        testDataFactory.seedPermissions("STATISTICS", URL, "POST");
    }

    @AfterEach
    void cleanUp() {
        testDataFactory.cleanup();
    }

    private User saveUser(String email) {
        User user = new User();
        user.setEmail(email);
        User saved = userRepository.save(user);
        jdbcTemplate.update("UPDATE users SET created_at = '2020-01-01 12:00:00' WHERE id = ?", saved.getId());
        return saved;
    }

    private MockHttpServletRequestBuilder recompute(Object body) throws Exception {
        return post(URL).with(testDataFactory.jwtWithPermission())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body instanceof String s ? s : objectMapper.writeValueAsString(body));
    }

    // ========== 200 ==========

    @Test
    @DisplayName("POST /recompute - 200: one user, one day gives one summary")
    void recompute_oneUser_returns200() throws Exception {
        User user = saveUser("a@example.com");
        saveUser("b@example.com");

        mockMvc.perform(recompute(new RecomputeRequest(user.getId(), yesterday, yesterday)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode", is(200)))
                .andExpect(jsonPath("$.data.processedUsers", is(1)))
                .andExpect(jsonPath("$.data.failedUsers", is(0)))
                .andExpect(jsonPath("$.data.summaries", is(1)));
    }

    @Test
    @DisplayName("POST /recompute - 200: without userId every user is recomputed")
    void recompute_allUsers_returns200() throws Exception {
        saveUser("a@example.com");
        saveUser("b@example.com");

        mockMvc.perform(recompute(new RecomputeRequest(null, yesterday.minusDays(2), yesterday)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.processedUsers", is(2)))
                .andExpect(jsonPath("$.data.summaries", is(6)));
    }

    // ========== 400 ==========

    @Test
    @DisplayName("POST /recompute - 400: from after to")
    void recompute_fromAfterTo_returns400() throws Exception {
        mockMvc.perform(recompute(new RecomputeRequest(null, yesterday, yesterday.minusDays(1))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /recompute - 400: to is today")
    void recompute_toToday_returns400() throws Exception {
        mockMvc.perform(recompute(new RecomputeRequest(null, yesterday, LocalDate.now())))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /recompute - 400: to is in the future")
    void recompute_toFuture_returns400() throws Exception {
        mockMvc.perform(recompute(new RecomputeRequest(null, yesterday, LocalDate.now().plusDays(3))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /recompute - 400: range longer than 366 days")
    void recompute_tooLong_returns400() throws Exception {
        mockMvc.perform(recompute(new RecomputeRequest(null, yesterday.minusDays(366), yesterday)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /recompute - 400: missing from and to")
    void recompute_missingDates_returns400() throws Exception {
        mockMvc.perform(recompute("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode", is(400)));
    }

    @Test
    @DisplayName("POST /recompute - 400: bad date format")
    void recompute_badDateFormat_returns400() throws Exception {
        mockMvc.perform(recompute("{\"from\":\"15/12/2026\",\"to\":\"16/12/2026\"}"))
                .andExpect(status().isBadRequest());
    }

    // ========== 404, 401, 403 ==========

    @Test
    @DisplayName("POST /recompute - 404: unknown user")
    void recompute_unknownUser_returns404() throws Exception {
        mockMvc.perform(recompute(new RecomputeRequest(999999L, yesterday, yesterday)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /recompute - 401: no token")
    void recompute_noToken_returns401() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RecomputeRequest(null, yesterday, yesterday))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /recompute - 403: no permission")
    void recompute_noPermission_returns403() throws Exception {
        mockMvc.perform(post(URL).with(testDataFactory.jwtWithoutPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RecomputeRequest(null, yesterday, yesterday))))
                .andExpect(status().isForbidden());
    }
}
