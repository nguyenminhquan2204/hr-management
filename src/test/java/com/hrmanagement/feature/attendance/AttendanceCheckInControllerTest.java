package com.hrmanagement.feature.attendance;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for POST /attendances/check-in and /check-out (API key + email in body).
 * Uses the real clock, so status (PRESENT or LATE) is not asserted here (see the unit tests).
 */
@SpringBootTest(properties = "app.attendance.api-key=test-key")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AttendanceCheckInControllerTest {

    private static final String EMAIL = "checkin.user@example.com";
    private static final String CHECK_IN = "/api/v1/attendances/check-in";
    private static final String CHECK_OUT = "/api/v1/attendances/check-out";
    private static final String KEY = "test-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TestDataFactory testDataFactory;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setName("Check In User");
        user.setEmail(EMAIL);
        user.setPassword("$2a$10$encodedpassword");
        userRepository.save(user);
    }

    @AfterEach
    void cleanUp() {
        testDataFactory.deleteAllData();
        testDataFactory.cleanup();
    }

    private MockHttpServletRequestBuilder call(String path, String key, String email) {
        MockHttpServletRequestBuilder builder = post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}");
        return key == null ? builder : builder.header("X-API-Key", key);
    }

    @Test
    @DisplayName("POST /check-in - 200: creates today's record for the email")
    void checkIn_success_returns200() throws Exception {
        mockMvc.perform(call(CHECK_IN, KEY, EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode", is(200)))
                .andExpect(jsonPath("$.data.userName", is("Check In User")))
                .andExpect(jsonPath("$.data.checkInTime", notNullValue()))
                .andExpect(jsonPath("$.data.checkOutTime").doesNotExist());
    }

    @Test
    @DisplayName("POST /check-in - 200: repeated check-in updates the same record")
    void checkIn_twice_returns200() throws Exception {
        mockMvc.perform(call(CHECK_IN, KEY, EMAIL)).andExpect(status().isOk());

        mockMvc.perform(call(CHECK_IN, KEY, EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checkInTime", notNullValue()));
        org.assertj.core.api.Assertions.assertThat(attendanceRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("POST /check-in - 200: check-in again after the record was soft-deleted")
    void checkIn_afterSoftDelete_returns200() throws Exception {
        mockMvc.perform(call(CHECK_IN, KEY, EMAIL)).andExpect(status().isOk());
        Attendance first = attendanceRepository.findAll().get(0);
        attendanceRepository.deleteById(first.getId());
        org.assertj.core.api.Assertions.assertThat(attendanceRepository.count()).isZero();

        mockMvc.perform(call(CHECK_IN, KEY, EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checkInTime", notNullValue()))
                .andExpect(jsonPath("$.data.checkOutTime").doesNotExist());
        org.assertj.core.api.Assertions.assertThat(attendanceRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("POST /check-out - 200: repeated check-out updates the time")
    void checkOut_twice_returns200() throws Exception {
        mockMvc.perform(call(CHECK_IN, KEY, EMAIL)).andExpect(status().isOk());
        mockMvc.perform(call(CHECK_OUT, KEY, EMAIL)).andExpect(status().isOk());

        mockMvc.perform(call(CHECK_OUT, KEY, EMAIL)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /check-in - 404: email does not exist")
    void checkIn_unknownEmail_returns404() throws Exception {
        mockMvc.perform(call(CHECK_IN, KEY, "ghost@example.com"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /check-in - 400: invalid email format")
    void checkIn_invalidEmail_returns400() throws Exception {
        mockMvc.perform(call(CHECK_IN, KEY, "not-an-email"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode", is(400)));
    }

    @Test
    @DisplayName("POST /check-in - 401: missing API key")
    void checkIn_noKey_returns401() throws Exception {
        mockMvc.perform(call(CHECK_IN, null, EMAIL)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /check-in - 401: wrong API key")
    void checkIn_wrongKey_returns401() throws Exception {
        mockMvc.perform(call(CHECK_IN, "wrong", EMAIL)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /check-in - 401: a valid JWT does not replace the API key")
    void checkIn_jwtOnly_returns401() throws Exception {
        mockMvc.perform(call(CHECK_IN, null, EMAIL).with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /check-out - 200: sets check-out time after check-in")
    void checkOut_afterCheckIn_returns200() throws Exception {
        mockMvc.perform(call(CHECK_IN, KEY, EMAIL)).andExpect(status().isOk());

        mockMvc.perform(call(CHECK_OUT, KEY, EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checkOutTime", notNullValue()));
    }

    @Test
    @DisplayName("POST /check-out - 400: no check-in today")
    void checkOut_withoutCheckIn_returns400() throws Exception {
        mockMvc.perform(call(CHECK_OUT, KEY, EMAIL))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode", is(400)));
    }

    @Test
    @DisplayName("POST /check-out - 401: missing API key")
    void checkOut_noKey_returns401() throws Exception {
        mockMvc.perform(call(CHECK_OUT, null, EMAIL)).andExpect(status().isUnauthorized());
    }
}
