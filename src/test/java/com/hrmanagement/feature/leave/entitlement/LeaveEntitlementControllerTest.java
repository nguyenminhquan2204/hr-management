package com.hrmanagement.feature.leave.entitlement;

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

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Leave ledger API against MySQL: POST, GET /users/{id}, GET /me. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LeaveEntitlementControllerTest {

    private static final String BASE = "/api/v1/leave-entitlements";
    private static final String USERS = BASE + "/users/{userId}";
    private static final String ME = BASE + "/me";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TestDataFactory testDataFactory;

    @BeforeEach
    void setUp() {
        testDataFactory.deleteAllData();
        testDataFactory.seedPermissions("LEAVE_ENTITLEMENT", BASE, "POST");
        testDataFactory.seedPermissions("LEAVE_ENTITLEMENT", USERS, "GET");
        testDataFactory.seedPermissions("LEAVE_ENTITLEMENT", ME, "GET");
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
        return jwt().jwt(j -> j.subject(user.getEmail())
                .claim("userId", user.getId())
                .claim("roles", List.of("ROLE_TEST_ROLE")));
    }

    private String body(Long userId, int year, String kind, String hours, String note) {
        return """
                {"userId":%d,"year":%d,"kind":"%s","hours":%s,"note":%s}
                """.formatted(userId, year, kind, hours, note == null ? "null" : "\"" + note + "\"");
    }

    private int thisYear() {
        return LocalDate.now().getYear();
    }

    // ========== POST ==========

    @Test
    @DisplayName("POST - 201: GRANT is saved, and the balance follows")
    void create_grant_returns201() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(user.getId(), thisYear(), "GRANT", "120", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.kind", is("GRANT")))
                .andExpect(jsonPath("$.data.hours", is(120.0)))
                .andExpect(jsonPath("$.data.userId", is(user.getId().intValue())));

        mockMvc.perform(get(USERS, user.getId()).with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.grantedHours", is(120.0)))
                .andExpect(jsonPath("$.data.defaultGrantApplied", is(false)))
                .andExpect(jsonPath("$.data.remainingHours", is(120.0)))
                .andExpect(jsonPath("$.data.entries", hasSize(1)));
    }

    @Test
    @DisplayName("POST - 201: negative ADJUST with a note lowers the remaining hours")
    void create_negativeAdjust_returns201() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(user.getId(), thisYear(), "ADJUST", "-16", "Unpaid correction")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.note", is("Unpaid correction")));

        mockMvc.perform(get(USERS, user.getId()).with(testDataFactory.jwtWithPermission()))
                .andExpect(jsonPath("$.data.grantedHours", is(96.0)))
                .andExpect(jsonPath("$.data.defaultGrantApplied", is(true)))
                .andExpect(jsonPath("$.data.adjustedHours", is(-16.0)))
                .andExpect(jsonPath("$.data.remainingHours", is(80.0)));
    }

    @Test
    @DisplayName("POST - 400: ADJUST without a note")
    void create_adjustWithoutNote_returns400() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(user.getId(), thisYear(), "ADJUST", "8", null)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST - 400: GRANT with zero hours")
    void create_grantZero_returns400() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(user.getId(), thisYear(), "GRANT", "0", null)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST - 400: missing fields, unknown kind and year out of range")
    void create_invalidBody_returns400() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(user.getId(), thisYear(), "BONUS", "8", null)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(user.getId(), 1999, "GRANT", "8", null)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST - 404: user does not exist")
    void create_userNotFound_returns404() throws Exception {
        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(999_999L, thisYear(), "GRANT", "96", null)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST - 401 without a token, 403 without permission")
    void create_unauthorized() throws Exception {
        User user = saveUser("a@example.com");
        String json = body(user.getId(), thisYear(), "GRANT", "96", null);

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithoutPermission())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isForbidden());
    }

    // ========== GET /users/{userId} ==========

    @Test
    @DisplayName("GET /users/{id} - 200: user without lines gets the default balance")
    void getByUser_noLines_returnsDefault() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(get(USERS, user.getId()).param("year", "2026")
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.year", is(2026)))
                .andExpect(jsonPath("$.data.grantedHours", is(96.0)))
                .andExpect(jsonPath("$.data.usedHours", is(0.0)))
                .andExpect(jsonPath("$.data.remainingHours", is(96.0)))
                .andExpect(jsonPath("$.data.entries", hasSize(0)));
    }

    @Test
    @DisplayName("GET /users/{id} - lines of another year are not mixed in")
    void getByUser_otherYear_notMixed() throws Exception {
        User user = saveUser("a@example.com");
        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(user.getId(), 2026, "GRANT", "120", null))).andExpect(status().isCreated());

        mockMvc.perform(get(USERS, user.getId()).param("year", "2027")
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(jsonPath("$.data.grantedHours", is(96.0)))
                .andExpect(jsonPath("$.data.entries", hasSize(0)));
    }

    @Test
    @DisplayName("GET /users/{id} - 404 unknown user, 400 bad year, 401, 403")
    void getByUser_errors() throws Exception {
        User user = saveUser("a@example.com");

        mockMvc.perform(get(USERS, 999_999L).with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(USERS, user.getId()).param("year", "1900")
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(USERS, user.getId()).param("year", "abc")
                        .with(testDataFactory.jwtWithPermission()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(USERS, user.getId())).andExpect(status().isUnauthorized());
        mockMvc.perform(get(USERS, user.getId()).with(testDataFactory.jwtWithoutPermission()))
                .andExpect(status().isForbidden());
    }

    // ========== GET /me ==========

    @Test
    @DisplayName("GET /me - 200: returns only the ledger of the caller")
    void getMine_returnsOwnLedger() throws Exception {
        User me = saveUser("me@example.com");
        User other = saveUser("other@example.com");
        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(me.getId(), thisYear(), "GRANT", "100", null))).andExpect(status().isCreated());
        mockMvc.perform(post(BASE).with(testDataFactory.jwtWithPermission())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(other.getId(), thisYear(), "GRANT", "50", null))).andExpect(status().isCreated());

        mockMvc.perform(get(ME).with(jwtOf(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId", is(me.getId().intValue())))
                .andExpect(jsonPath("$.data.grantedHours", is(100.0)))
                .andExpect(jsonPath("$.data.entries", hasSize(1)));
    }

    @Test
    @DisplayName("GET /me - 401 without a token, 403 without permission")
    void getMine_unauthorized() throws Exception {
        mockMvc.perform(get(ME)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ME).with(testDataFactory.jwtWithoutPermission()))
                .andExpect(status().isForbidden());
    }
}
