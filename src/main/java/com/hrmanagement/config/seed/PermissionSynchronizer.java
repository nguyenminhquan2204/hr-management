package com.hrmanagement.config.seed;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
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
 * Makes the DB match PermissionCatalog: removes permissions that are no longer in it,
 * adds missing ones and grants them to the default roles. Safe to run on every startup.
 * Only NEW permissions are granted, so manual role changes made by admins are kept.
 * WARNING: permissions created by hand through the API are not in the catalog and get removed.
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
        prune();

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

    /**
     * Removes permissions that are no longer in PermissionCatalog (catalog is the source of truth).
     * Also unlinks them from all roles. Runs before adding, so it never touches new entries.
     */
    private void prune() {
        Set<String> keep = PermissionCatalog.ENTRIES.stream()
                .map(e -> key(e.apiPath(), e.method()))
                .collect(Collectors.toSet());

        List<Long> staleIds = permissionRepository.findAll().stream()
                .filter(p -> !keep.contains(key(p.getApiPath(), p.getMethod())))
                .map(Permission::getId)
                .toList();

        if (!staleIds.isEmpty()) {
            permissionRepository.deleteRoleLinksByPermissionIds(staleIds);
            permissionRepository.hardDeleteByIds(staleIds);
            log.info(">>> Removed {} permissions not in catalog", staleIds.size());
        }
    }

    private static String key(String apiPath, String method) {
        return method + " " + apiPath;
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
