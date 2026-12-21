package com.hrmanagement.common;

import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.feature.permission.Permission;
import com.hrmanagement.feature.permission.PermissionRepository;
import com.hrmanagement.feature.role.Role;
import com.hrmanagement.feature.role.RoleRepository;
import com.hrmanagement.security.PermissionAuthorizationManager;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/**
 * Seeds Permission + Role for integration tests and creates mock JWTs
 * with the correct roles claim to pass the RBAC check.
 */
@Component
public class TestDataFactory {

    private final PermissionRepository permissionRepository;
    private final RoleRepository roleRepository;
    private final PermissionAuthorizationManager permissionAuthorizationManager;
    private final JdbcTemplate jdbcTemplate;

    private static final String TEST_ROLE_NAME = "TEST_ROLE";

    public TestDataFactory(
            PermissionRepository permissionRepository,
            RoleRepository roleRepository,
            PermissionAuthorizationManager permissionAuthorizationManager,
            JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.permissionRepository = permissionRepository;
        this.roleRepository = roleRepository;
        this.permissionAuthorizationManager = permissionAuthorizationManager;
    }

    /**
     * Seeds permissions for one module (e.g. CRUD /api/v1/users).
     * Creates a Role with all those permissions and reloads the cache.
     *
     * @param module   module name (e.g. "USERS")
     * @param apiPath  ant pattern (e.g. "/api/v1/users/**")
     * @param methods  HTTP methods to seed (e.g. "GET", "POST", "PUT", "DELETE")
     */
    @Transactional
    public void seedPermissions(String module, String apiPath, String... methods) {
        List<Permission> permissions = new ArrayList<>();
        for (String method : methods) {
            // PermissionSynchronizer may already have inserted this (path, method) at startup: reuse it
            Permission perm = permissionRepository.findAll().stream()
                    .filter(p -> apiPath.equals(p.getApiPath()) && method.equals(p.getMethod()))
                    .findFirst()
                    .orElseGet(() -> {
                        Permission created = new Permission();
                        created.setName(module + "_" + method);
                        created.setApiPath(apiPath);
                        created.setMethod(method);
                        created.setModule(module);
                        return permissionRepository.save(created);
                    });
            permissions.add(perm);
        }

        Role role = roleRepository.findByName(TEST_ROLE_NAME).orElseGet(() -> {
            Role r = new Role();
            r.setName(TEST_ROLE_NAME);
            r.setDescription("Role for integration tests");
            return roleRepository.save(r);
        });

        role.getPermissions().addAll(permissions);
        roleRepository.save(role);

        // Reload cache so PermissionAuthorizationManager picks up the new permissions
        permissionAuthorizationManager.loadCache();
    }

    /**
     * Mock JWT with TEST_ROLE: passes the RBAC check for seeded permissions.
     */
    public RequestPostProcessor jwtWithPermission() {
        return jwtWithPermission("test@example.com");
    }

    /**
     * Mock JWT with TEST_ROLE and a custom subject (email).
     * Used by /auth/me tests where the subject must match the email in the DB.
     */
    public RequestPostProcessor jwtWithPermission(String email) {
        return jwt().jwt(j -> j
                .subject(email)
                .claim("userId", 1L)
                .claim("roles", List.of("ROLE_" + TEST_ROLE_NAME)));
    }

    /**
     * Mock JWT without a role: results in 403 Forbidden.
     */
    public RequestPostProcessor jwtWithoutPermission() {
        return jwt().jwt(j -> j
                .subject("noperm@example.com")
                .claim("userId", 999L)
                .claim("roles", List.of()));
    }

    /**
     * Sets the SecurityContext as a logged-in user with this id (JWT "userId" claim), for service
     * and unit tests that call services directly. Clear it with SecurityContextHolder.clearContext().
     */
    public static void actAsUser(long userId) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("user" + userId + "@example.com")
                .claim("userId", userId)
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }

    /**
     * Cleans up all test data. Call in @AfterEach.
     * Roles must be deleted first (FK to permission via join table).
     */
    public void cleanup() {
        deleteAllData();
        permissionAuthorizationManager.loadCache();
    }

    /**
     * Hard-deletes every row of every table, in FK-safe order.
     * Repository deleteAll() cannot be used: entities are soft-deleted, so rows would stay
     * and break unique keys in the next test.
     */
    public void deleteAllData() {
        for (String table : List.of("refresh_tokens", "attendance_daily_summaries", "attendances", "leave_entitlements", "leave_requests", "overtime_requests", "user_role",
                "permission_role", "holidays", "users", "roles", "permissions", "companies")) {
            jdbcTemplate.execute("DELETE FROM " + table);
        }
    }
}
