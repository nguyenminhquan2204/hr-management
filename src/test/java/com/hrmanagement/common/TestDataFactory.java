package com.hrmanagement.common;

import java.util.ArrayList;
import java.util.List;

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

    private static final String TEST_ROLE_NAME = "TEST_ROLE";

    public TestDataFactory(
            PermissionRepository permissionRepository,
            RoleRepository roleRepository,
            PermissionAuthorizationManager permissionAuthorizationManager) {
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
            Permission perm = new Permission();
            perm.setName(module + "_" + method);
            perm.setApiPath(apiPath);
            perm.setMethod(method);
            perm.setModule(module);
            permissions.add(permissionRepository.save(perm));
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
     * Cleans up all test data. Call in @AfterEach.
     * Roles must be deleted first (FK to permission via join table).
     */
    public void cleanup() {
        roleRepository.deleteAll();
        permissionRepository.deleteAll();
        permissionAuthorizationManager.loadCache();
    }
}
