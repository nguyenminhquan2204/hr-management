package com.hrmanagement.entity;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.attendance.Attendance;
import com.hrmanagement.feature.attendance.AttendanceRepository;
import com.hrmanagement.feature.auth.RefreshToken;
import com.hrmanagement.feature.auth.RefreshTokenRepository;
import com.hrmanagement.feature.company.CompanyService;
import com.hrmanagement.feature.company.dto.CompanyResponse;
import com.hrmanagement.feature.company.dto.CreateCompanyRequest;
import com.hrmanagement.feature.company.dto.UpdateCompanyRequest;
import com.hrmanagement.feature.role.RoleService;
import com.hrmanagement.feature.role.dto.CreateRoleRequest;
import com.hrmanagement.feature.role.dto.RoleResponse;
import com.hrmanagement.feature.user.UserService;
import com.hrmanagement.feature.user.dto.CreateUserRequest;
import com.hrmanagement.feature.user.dto.UserResponse;
import com.hrmanagement.util.constant.AttendanceStatusEnum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Audit fields and soft delete against a real MySQL (profile "test"). */
@SpringBootTest
@ActiveProfiles("test")
class AuditSoftDeleteIntegrationTest {

    @Autowired
    private CompanyService companyService;
    @Autowired
    private UserService userService;
    @Autowired
    private RoleService roleService;
    @Autowired
    private AttendanceRepository attendanceRepository;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private TestDataFactory testDataFactory;

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        testDataFactory.deleteAllData();
    }

    private void actAs(long userId) {
        TestDataFactory.actAsUser(userId);
    }

    private Object column(String table, long id, String column) {
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM " + table + " WHERE id = ?", Object.class, id);
    }

    @Test
    @DisplayName("create and update: fill created_by, updated_by and timestamps from the caller")
    void createAndUpdate_fillAuditColumns() {
        actAs(11L);
        CompanyResponse created = companyService.create(new CreateCompanyRequest("Audit Co", null, null, null));
        assertThat(column("companies", created.id(), "created_by")).isEqualTo(11L);
        assertThat(column("companies", created.id(), "created_at")).isNotNull();
        assertThat(column("companies", created.id(), "deleted_at")).isNull();

        actAs(12L);
        companyService.update(new UpdateCompanyRequest(created.id(), "Audit Co 2", null, null, null));
        assertThat(column("companies", created.id(), "created_by")).isEqualTo(11L);
        assertThat(column("companies", created.id(), "updated_by")).isEqualTo(12L);
    }

    @Test
    @DisplayName("create without a caller: created_by stays NULL")
    void create_withoutCaller_leavesNull() {
        CompanyResponse created = companyService.create(new CreateCompanyRequest("System Co", null, null, null));

        assertThat(column("companies", created.id(), "created_by")).isNull();
    }

    @Test
    @DisplayName("delete company: row stays with deleted_at/deleted_by, is hidden, users lose the company")
    void deleteCompany_softDeletesAndUnlinksUsers() {
        actAs(99L);
        CompanyResponse company = companyService.create(new CreateCompanyRequest("Gone Co", null, null, null));
        UserResponse user = userService.create(new CreateUserRequest(
                "Bob", "bob@example.com", "secret1", null, null, null, null, company.id(), null));

        companyService.delete(company.id());

        assertThat(column("companies", company.id(), "deleted_by")).isEqualTo(99L);
        assertThat(column("companies", company.id(), "deleted_at")).isNotNull();
        assertThatThrownBy(() -> companyService.getById(company.id()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(userService.getById(user.id()).company()).isNull();
    }

    @Test
    @DisplayName("delete user: hides attendance, revokes refresh tokens, frees nothing else")
    void deleteUser_cascadesToAttendanceAndTokens() {
        actAs(99L);
        UserResponse user = userService.create(new CreateUserRequest(
                "Carol", "carol@example.com", "secret1", null, null, null, null, null, null));
        Long userId = user.id();
        saveAttendanceAndToken(userId);

        userService.delete(userId);

        assertThat(column("users", userId, "deleted_by")).isEqualTo(99L);
        assertThat(attendanceRepository.count()).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_by FROM attendances WHERE user_id = ?", Long.class, userId))
                .isEqualTo(99L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT revoked FROM refresh_tokens WHERE user_id = ?", Boolean.class, userId)).isTrue();
        assertThatThrownBy(() -> userService.getById(userId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("delete role: users no longer see the deleted role")
    void deleteRole_hiddenFromUsers() {
        actAs(99L);
        RoleResponse role = roleService.create(new CreateRoleRequest("TEMP_ROLE", null, List.of()));
        UserResponse user = userService.create(new CreateUserRequest(
                "Dan", "dan@example.com", "secret1", null, null, null, null, null, List.of(role.id())));
        assertThat(user.roles()).hasSize(1);

        roleService.delete(role.id());

        assertThat(userService.getById(user.id()).roles()).isEmpty();
        assertThat(column("roles", role.id(), "deleted_by")).isEqualTo(99L);
    }

    private void saveAttendanceAndToken(Long userId) {
        var userRef = jdbcTemplateUser(userId);
        Attendance attendance = new Attendance();
        attendance.setUser(userRef);
        attendance.setWorkDate(LocalDate.now());
        attendance.setStatus(AttendanceStatusEnum.PRESENT);
        attendanceRepository.save(attendance);

        RefreshToken token = new RefreshToken();
        token.setToken("hash-" + userId);
        token.setUser(userRef);
        token.setExpiresAt(java.time.Instant.now().plusSeconds(3600));
        refreshTokenRepository.save(token);
    }

    private com.hrmanagement.feature.user.User jdbcTemplateUser(Long userId) {
        com.hrmanagement.feature.user.User ref = new com.hrmanagement.feature.user.User();
        ref.setId(userId);
        return ref;
    }
}
