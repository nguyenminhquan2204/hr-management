package com.hrmanagement.config.seed;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.hrmanagement.feature.company.Company;
import com.hrmanagement.feature.company.CompanyRepository;
import com.hrmanagement.feature.permission.Permission;
import com.hrmanagement.feature.permission.PermissionRepository;
import com.hrmanagement.feature.role.Role;
import com.hrmanagement.feature.role.RoleRepository;
import com.hrmanagement.feature.user.User;
import com.hrmanagement.feature.user.UserRepository;
import com.hrmanagement.util.constant.GenderEnum;

/**
 * Seeds initial data on application startup.
 * Only runs when app.seed-data=true (dev/test environments).
 * If data already exists, it only adds missing permissions (see PermissionSynchronizer).
 */
@Component
@ConditionalOnProperty(name = "app.seed-data", havingValue = "true")
public class DatabaseSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSeeder.class);
    private static final String DEFAULT_PASSWORD = "123456";

    private final PermissionRepository permissionRepository;
    private final CompanyRepository companyRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PermissionSynchronizer permissionSynchronizer;

    public DatabaseSeeder(
            PermissionRepository permissionRepository,
            CompanyRepository companyRepository,
            RoleRepository roleRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            PermissionSynchronizer permissionSynchronizer) {
        this.permissionRepository = permissionRepository;
        this.companyRepository = companyRepository;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.permissionSynchronizer = permissionSynchronizer;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info(">>> Database already seeded, checking for missing permissions");
        } else {
            seedAll();
        }
        // Existing DB: add new permissions. Also reloads the RBAC cache.
        permissionSynchronizer.sync();
    }

    private void seedAll() {
        log.info(">>> Seeding database...");

        List<Permission> permissions = seedPermissions();
        List<Company> companies = seedCompanies();
        List<Role> roles = seedRoles(permissions);
        seedUsers(roles, companies);

        log.info(">>> Database seeded successfully");
    }

    // ═══════════════════════════════════════
    // Step 1: Permissions (21 records)
    // ═══════════════════════════════════════

    private List<Permission> seedPermissions() {
        List<Permission> permissions = PermissionCatalog.ENTRIES.stream()
                .map(e -> createPermission(e.name(), e.apiPath(), e.method(), e.module()))
                .toList();

        List<Permission> saved = permissionRepository.saveAll(permissions);
        log.info("Seeded {} permissions", saved.size());
        return saved;
    }

    private Permission createPermission(String name, String apiPath, String method, String module) {
        Permission permission = new Permission();
        permission.setName(name);
        permission.setApiPath(apiPath);
        permission.setMethod(method);
        permission.setModule(module);
        return permission;
    }

    // ═══════════════════════════════════════
    // Step 2: Companies (3 records)
    // ═══════════════════════════════════════

    private List<Company> seedCompanies() {
        List<Company> companies = List.of(
                createCompany("TechCorp", "Education platform", "Ha Noi"),
                createCompany("ABC Software", "IT outsourcing", "Ho Chi Minh City"),
                createCompany("Bla Bla Corporation", "Technology company", "Da Nang"));

        List<Company> saved = companyRepository.saveAll(companies);
        log.info("Seeded {} companies", saved.size());
        return saved;
    }

    private Company createCompany(String name, String description, String address) {
        Company company = new Company();
        company.setName(name);
        company.setDescription(description);
        company.setAddress(address);
        return company;
    }

    // ═══════════════════════════════════════
    // Step 3: Roles (4 records)
    // ═══════════════════════════════════════

    private List<Role> seedRoles(List<Permission> allPermissions) {
        List<Role> roles = new ArrayList<>();
        roles.add(createRole(PermissionCatalog.SUPER_ADMIN, "Full system access", allPermissions));
        roles.add(createRole("HR", "Human resources management", grantsFor("HR", allPermissions)));
        roles.add(createRole("MANAGER", "Department manager", grantsFor("MANAGER", allPermissions)));
        roles.add(createRole("USER", "Regular employee", grantsFor("USER", allPermissions)));

        List<Role> saved = roleRepository.saveAll(roles);
        log.info("Seeded {} roles", saved.size());
        return saved;
    }

    private List<Permission> grantsFor(String roleName, List<Permission> all) {
        return filterPermissions(all, PermissionCatalog.ROLE_GRANTS.get(roleName).toArray(String[]::new));
    }

    private Role createRole(String name, String description, List<Permission> permissions) {
        Role role = new Role();
        role.setName(name);
        role.setDescription(description);
        role.setPermissions(permissions);
        return role;
    }

    private List<Permission> filterPermissions(List<Permission> all, String... names) {
        List<String> nameList = List.of(names);
        return all.stream()
                .filter(p -> nameList.contains(p.getName()))
                .toList();
    }

    // ═══════════════════════════════════════
    // Step 4: Users (4 records)
    // ═══════════════════════════════════════

    private void seedUsers(List<Role> allRoles, List<Company> allCompanies) {
        String encodedPassword = passwordEncoder.encode(DEFAULT_PASSWORD);

        Role superAdminRole = findRole(allRoles, "SUPER_ADMIN");
        Role hrRole = findRole(allRoles, "HR");
        Role managerRole = findRole(allRoles, "MANAGER");
        Role userRole = findRole(allRoles, "USER");

        Company techCorp = findCompany(allCompanies, "TechCorp");
        Company abc = findCompany(allCompanies, "ABC Software");
        Company blabla = findCompany(allCompanies, "Bla Bla Corporation");

        List<User> users = List.of(
                createUser("Super Admin", "admin@example.com", encodedPassword,
                        30, GenderEnum.MALE, "Ho Chi Minh City",
                        techCorp, List.of(superAdminRole)),

                createUser("HR Manager", "hr@example.com", encodedPassword,
                        28, GenderEnum.FEMALE, "Ha Noi",
                        abc, List.of(hrRole)),

                createUser("Department Manager", "manager@example.com", encodedPassword,
                        35, GenderEnum.MALE, "Da Nang",
                        blabla, List.of(managerRole)),

                createUser("Normal User", "user@example.com", encodedPassword,
                        25, GenderEnum.OTHER, "Ho Chi Minh City",
                        techCorp, List.of(userRole)));

        userRepository.saveAll(users);
        log.info("Seeded {} users (password for all: {})", users.size(), DEFAULT_PASSWORD);
    }

    private User createUser(String name, String email, String encodedPassword,
            int age, GenderEnum gender, String address,
            Company company, List<Role> roles) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(encodedPassword);
        user.setAge(age);
        user.setGender(gender);
        user.setAddress(address);
        user.setCompany(company);
        user.setRoles(roles);
        return user;
    }

    private Role findRole(List<Role> roles, String name) {
        return roles.stream()
                .filter(r -> r.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Role not found: " + name));
    }

    private Company findCompany(List<Company> companies, String name) {
        return companies.stream()
                .filter(c -> c.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Company not found: " + name));
    }
}