package com.hrmanagement.feature.holiday;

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
import com.hrmanagement.feature.holiday.dto.CreateHolidayRequest;
import com.hrmanagement.feature.holiday.dto.UpdateHolidayRequest;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HolidayControllerTest {

    private static final LocalDate DATE = LocalDate.of(2026, 9, 2);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private HolidayRepository holidayRepository;

    @Autowired
    private TestDataFactory testDataFactory;

    @BeforeEach
    void setUp() {
        testDataFactory.deleteAllData();
        testDataFactory.seedPermissions("HOLIDAYS", "/api/v1/holidays", "GET", "POST", "PUT");
        testDataFactory.seedPermissions("HOLIDAYS", "/api/v1/holidays/**", "GET", "DELETE");
    }

    @AfterEach
    void cleanUp() {
        testDataFactory.cleanup();
    }

    private Holiday saveHoliday(LocalDate date, String name) {
        Holiday h = new Holiday();
        h.setHolidayDate(date);
        h.setName(name);
        return holidayRepository.save(h);
    }

    // ========== POST ==========

    @Test
    @DisplayName("POST /holidays - 201: creates holiday")
    void create_success_returns201() throws Exception {
        mockMvc.perform(post("/api/v1/holidays")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateHolidayRequest(DATE, "National Day"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusCode", is(201)))
                .andExpect(jsonPath("$.data.id", notNullValue()))
                .andExpect(jsonPath("$.data.holidayDate", is("2026-09-02")))
                .andExpect(jsonPath("$.data.name", is("National Day")));
    }

    @Test
    @DisplayName("POST /holidays - 400: missing date and blank name")
    void create_invalidBody_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/holidays")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode", is(400)));
    }

    @Test
    @DisplayName("POST /holidays - 400: invalid date format")
    void create_badDateFormat_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/holidays")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"holidayDate\":\"02/09/2026\",\"name\":\"X\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /holidays - 409: same date twice")
    void create_duplicateDate_returns409() throws Exception {
        saveHoliday(DATE, "National Day");

        mockMvc.perform(post("/api/v1/holidays")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateHolidayRequest(DATE, "Other"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.statusCode", is(409)));
    }

    @Test
    @DisplayName("POST /holidays - 401: no token")
    void create_noToken_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/holidays")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateHolidayRequest(DATE, "X"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /holidays - 403: no permission")
    void create_noPermission_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/holidays")
                        .with(testDataFactory.jwtWithoutPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateHolidayRequest(DATE, "X"))))
                .andExpect(status().isForbidden());
    }

    // ========== GET ==========

    @Test
    @DisplayName("GET /holidays - 200: lists sorted by date, filtered by year")
    void getAll_filterByYear_returnsOnlyThatYear() throws Exception {
        saveHoliday(LocalDate.of(2026, 9, 2), "National Day");
        saveHoliday(LocalDate.of(2026, 1, 1), "New Year");
        saveHoliday(LocalDate.of(2027, 1, 1), "New Year 2027");

        mockMvc.perform(get("/api/v1/holidays").param("year", "2026")
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.result", hasSize(2)))
                .andExpect(jsonPath("$.data.result[0].holidayDate", is("2026-01-01")))
                .andExpect(jsonPath("$.data.result[1].holidayDate", is("2026-09-02")))
                .andExpect(jsonPath("$.data.meta.total", is(2)));
    }

    @Test
    @DisplayName("GET /holidays - 200: without year lists all years")
    void getAll_noYear_returnsAll() throws Exception {
        saveHoliday(LocalDate.of(2026, 9, 2), "A");
        saveHoliday(LocalDate.of(2027, 1, 1), "B");

        mockMvc.perform(get("/api/v1/holidays").with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.result", hasSize(2)));
    }

    @Test
    @DisplayName("GET /holidays - 400: year is not a number")
    void getAll_badYear_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/holidays").param("year", "abc")
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /holidays - 401: no token")
    void getAll_noToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/holidays")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /holidays - 403: no permission")
    void getAll_noPermission_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/holidays").with(testDataFactory.jwtWithoutPermission()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /holidays/{id} - 200: returns holiday")
    void getById_success_returns200() throws Exception {
        Holiday saved = saveHoliday(DATE, "National Day");

        mockMvc.perform(get("/api/v1/holidays/{id}", saved.getId())
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name", is("National Day")));
    }

    @Test
    @DisplayName("GET /holidays/{id} - 404: not found")
    void getById_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/holidays/{id}", 999999)
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isNotFound());
    }

    // ========== PUT ==========

    @Test
    @DisplayName("PUT /holidays - 200: updates name and date")
    void update_success_returns200() throws Exception {
        Holiday saved = saveHoliday(DATE, "Old");

        mockMvc.perform(put("/api/v1/holidays")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateHolidayRequest(saved.getId(), DATE.plusDays(1), "New"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name", is("New")))
                .andExpect(jsonPath("$.data.holidayDate", is("2026-09-03")));
    }

    @Test
    @DisplayName("PUT /holidays - 200: keeping the same date is allowed")
    void update_sameDate_returns200() throws Exception {
        Holiday saved = saveHoliday(DATE, "Old");

        mockMvc.perform(put("/api/v1/holidays")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateHolidayRequest(saved.getId(), DATE, "Renamed"))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("PUT /holidays - 409: date belongs to another holiday")
    void update_dateUsedByOther_returns409() throws Exception {
        saveHoliday(DATE, "A");
        Holiday other = saveHoliday(DATE.plusDays(1), "B");

        mockMvc.perform(put("/api/v1/holidays")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateHolidayRequest(other.getId(), DATE, "B"))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("PUT /holidays - 404: not found")
    void update_notFound_returns404() throws Exception {
        mockMvc.perform(put("/api/v1/holidays")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateHolidayRequest(999999L, DATE, "X"))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT /holidays - 400: missing id")
    void update_missingId_returns400() throws Exception {
        mockMvc.perform(put("/api/v1/holidays")
                        .with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"holidayDate\":\"2026-09-02\",\"name\":\"X\"}"))
                .andExpect(status().isBadRequest());
    }

    // ========== DELETE ==========

    @Test
    @DisplayName("DELETE /holidays/{id} - 200: soft deletes, then 404")
    void delete_success_thenNotFound() throws Exception {
        Holiday saved = saveHoliday(DATE, "A");

        mockMvc.perform(delete("/api/v1/holidays/{id}", saved.getId())
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/holidays/{id}", saved.getId())
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /holidays/{id} - 404: not found")
    void delete_notFound_returns404() throws Exception {
        mockMvc.perform(delete("/api/v1/holidays/{id}", 999999)
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /holidays/{id} - 403: no permission")
    void delete_noPermission_returns403() throws Exception {
        mockMvc.perform(delete("/api/v1/holidays/{id}", 1)
                        .with(testDataFactory.jwtWithoutPermission()))
                .andExpect(status().isForbidden());
    }
}
