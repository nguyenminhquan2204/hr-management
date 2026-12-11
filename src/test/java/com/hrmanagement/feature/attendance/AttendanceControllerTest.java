package com.hrmanagement.feature.attendance;

import tools.jackson.databind.ObjectMapper;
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

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.feature.attendance.dto.CreateAttendanceRequest;
import com.hrmanagement.feature.attendance.dto.UpdateAttendanceRequest;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.util.constant.AttendanceStatusEnum;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AttendanceControllerTest {

    private static final LocalDate DAY = LocalDate.of(2026, 3, 2);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TestDataFactory testDataFactory;

    private User user;

    @BeforeEach
    void setUp() {
        testDataFactory.seedPermissions("ATTENDANCES", "/api/v1/attendances", "GET", "POST", "PUT");
        testDataFactory.seedPermissions("ATTENDANCES", "/api/v1/attendances/**", "GET", "DELETE");
        User u = new User();
        u.setName("Alice");
        u.setEmail("alice.attendance@example.com");
        u.setPassword("$2a$10$encodedpassword");
        user = userRepository.save(u);
    }

    @AfterEach
    void cleanUp() {
        attendanceRepository.deleteAll();
        userRepository.deleteAll();
        testDataFactory.cleanup();
    }

    // ========== POST ==========

    @Test
    @DisplayName("POST /attendances - 201: creates record and returns body")
    void create_success_returns201() throws Exception {
        CreateAttendanceRequest request = new CreateAttendanceRequest(
                user.getId(), DAY, LocalTime.of(8, 30), LocalTime.of(17, 30), null);

        mockMvc.perform(post("/api/v1/attendances")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.statusCode", is(201)))
                .andExpect(jsonPath("$.data.id", notNullValue()))
                .andExpect(jsonPath("$.data.userName", is("Alice")))
                .andExpect(jsonPath("$.data.status", is("PRESENT")));
    }

    @Test
    @DisplayName("POST /attendances - 400: missing userId and workDate")
    void create_missingFields_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/attendances")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode", is(400)));
    }

    @Test
    @DisplayName("POST /attendances - 400: check-out before check-in")
    void create_checkOutBeforeCheckIn_returns400() throws Exception {
        CreateAttendanceRequest request = new CreateAttendanceRequest(
                user.getId(), DAY, LocalTime.of(17, 0), LocalTime.of(8, 0), null);

        mockMvc.perform(post("/api/v1/attendances")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode", is(400)));
    }

    @Test
    @DisplayName("POST /attendances - 404: user not found")
    void create_userNotFound_returns404() throws Exception {
        CreateAttendanceRequest request = new CreateAttendanceRequest(99999L, DAY, null, null, null);

        mockMvc.perform(post("/api/v1/attendances")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode", is(404)));
    }

    @Test
    @DisplayName("POST /attendances - 409: same user and date twice")
    void create_duplicate_returns409() throws Exception {
        attendanceRepository.save(buildAttendance());
        CreateAttendanceRequest request = new CreateAttendanceRequest(
                user.getId(), DAY, LocalTime.of(8, 0), null, null);

        mockMvc.perform(post("/api/v1/attendances")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.statusCode", is(409)));
    }

    @Test
    @DisplayName("POST /attendances - 401: no token")
    void create_noToken_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/attendances")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /attendances - 403: no permission")
    void create_noPermission_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/attendances")
                        .with(testDataFactory.jwtWithoutPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    // ========== GET /{id} ==========

    @Test
    @DisplayName("GET /attendances/{id} - 200: returns record")
    void getById_found_returns200() throws Exception {
        Attendance saved = attendanceRepository.save(buildAttendance());

        mockMvc.perform(get("/api/v1/attendances/{id}", saved.getId())
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode", is(200)))
                .andExpect(jsonPath("$.data.id", is(saved.getId().intValue())))
                .andExpect(jsonPath("$.data.workDate", is("2026-03-02")));
    }

    @Test
    @DisplayName("GET /attendances/{id} - 404: not found")
    void getById_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/attendances/{id}", 99999L)
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode", is(404)));
    }

    @Test
    @DisplayName("GET /attendances/{id} - 401: no token")
    void getById_noToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/attendances/{id}", 1L))
                .andExpect(status().isUnauthorized());
    }

    // ========== GET list ==========

    @Test
    @DisplayName("GET /attendances - 200: returns paginated list")
    void getAll_returns200WithPagination() throws Exception {
        attendanceRepository.save(buildAttendance());

        mockMvc.perform(get("/api/v1/attendances")
                        .with(testDataFactory.jwtWithPermission())
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode", is(200)))
                .andExpect(jsonPath("$.data.meta.page", is(1)))
                .andExpect(jsonPath("$.data.meta.pageSize", is(10)))
                .andExpect(jsonPath("$.data.meta.total", is(1)))
                .andExpect(jsonPath("$.data.result", notNullValue()));
    }

    // ========== PUT ==========

    @Test
    @DisplayName("PUT /attendances - 200: updates times and status")
    void update_success_returns200() throws Exception {
        Attendance saved = attendanceRepository.save(buildAttendance());
        UpdateAttendanceRequest request = new UpdateAttendanceRequest(
                saved.getId(), LocalTime.of(10, 0), LocalTime.of(18, 0), null);

        mockMvc.perform(put("/api/v1/attendances")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checkInTime", is("10:00:00")))
                .andExpect(jsonPath("$.data.status", is("LATE")));
    }

    @Test
    @DisplayName("PUT /attendances - 400: null id")
    void update_nullId_returns400() throws Exception {
        mockMvc.perform(put("/api/v1/attendances")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode", is(400)));
    }

    @Test
    @DisplayName("PUT /attendances - 404: not found")
    void update_notFound_returns404() throws Exception {
        UpdateAttendanceRequest request = new UpdateAttendanceRequest(99999L, null, null, null);

        mockMvc.perform(put("/api/v1/attendances")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode", is(404)));
    }

    // ========== DELETE ==========

    @Test
    @DisplayName("DELETE /attendances/{id} - 200: deletes record")
    void delete_success_returns200() throws Exception {
        Attendance saved = attendanceRepository.save(buildAttendance());

        mockMvc.perform(delete("/api/v1/attendances/{id}", saved.getId())
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode", is(200)));
    }

    @Test
    @DisplayName("DELETE /attendances/{id} - 404: not found")
    void delete_notFound_returns404() throws Exception {
        mockMvc.perform(delete("/api/v1/attendances/{id}", 99999L)
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode", is(404)));
    }

    // ========== helpers ==========

    private Attendance buildAttendance() {
        Attendance attendance = new Attendance();
        attendance.setUser(user);
        attendance.setWorkDate(DAY);
        attendance.setCheckInTime(LocalTime.of(8, 30));
        attendance.setStatus(AttendanceStatusEnum.PRESENT);
        return attendance;
    }
}
