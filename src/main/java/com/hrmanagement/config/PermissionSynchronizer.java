package com.hrmanagement.config;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.feature.permission.Permission;
import com.hrmanagement.feature.permission.PermissionRepository;
import com.hrmanagement.feature.role.Role;
import com.hrmanagement.feature.role.RoleRepository;
import com.hrmanagement.security.PermissionAuthorizationManager;

/**
 * Adds permissions from PermissionCatalog that are missing in an existing DB
 * and grants them to the default roles. Safe to run on every startup.
 * Only NEW permissions are granted, so manual role changes made by admins are kept.
 */
@Component
public class PermissionSynchronizer {

    private static final Logger log = LoggerFactory.getLogger(PermissionSynchronizer.class);

    private final PermissionRepository permissionRepository;
    private final RoleRepository roleRepository;
    private final PermissionAuthorizationManager authorizationManager;

    public PermissionSynchronizer(PermissionRepository permissionRepository,
            RoleRepository roleRepository,
            PermissionAuthorizationManager authorizationManager) {
        this.permissionRepository = permissionRepository;
        this.roleRepository = roleRepository;
        this.authorizationManager = authorizationManager;
    }

    @Transactional
    public void sync() {
        List<Permission> created = PermissionCatalog.ENTRIES.stream()
                .filter(e -> !permissionRepository.existsByApiPathAndMethod(e.apiPath(), e.method()))
                .map(this::toPermission)
                .toList();

        if (!created.isEmpty()) {
            permissionRepository.saveAll(created);
            created.forEach(this::grantToDefaultRoles);
            log.info(">>> Added {} missing permissions", created.size());
        }

        // Always reload: the cache is built before the seeder runs
        authorizationManager.loadCache();
    }

    private Permission toPermission(PermissionCatalog.Entry entry) {
        Permission permission = new Permission();
        permission.setName(entry.name());
        permission.setApiPath(entry.apiPath());
        permission.setMethod(entry.method());
        permission.setModule(entry.module());
        return permission;
    }

    private void grantToDefaultRoles(Permission permission) {
        grant(PermissionCatalog.SUPER_ADMIN, permission);
        PermissionCatalog.ROLE_GRANTS.forEach((roleName, names) -> {
            if (names.contains(permission.getName())) {
                grant(roleName, permission);
            }
        });
    }

    // A role may not exist in this DB (renamed or removed): skip it
    private void grant(String roleName, Permission permission) {
        Optional<Role> role = roleRepository.findByName(roleName);
        role.ifPresent(r -> r.getPermissions().add(permission));
    }
}
