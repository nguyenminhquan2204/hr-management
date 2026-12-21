package com.hrmanagement.config.seed;

import java.util.List;
import java.util.Map;

/**
 * Single source of truth for the default permissions and which role gets which.
 * Used by DatabaseSeeder (fresh DB) and PermissionSynchronizer (existing DB).
 * To add an endpoint permission: add one ENTRIES line, and list it in ROLE_GRANTS if needed.
 */
public final class PermissionCatalog {

    public record Entry(String name, String apiPath, String method, String module) {
    }

    /** SUPER_ADMIN always receives every permission. */
    public static final String SUPER_ADMIN = "SUPER_ADMIN";

    public static final List<Entry> ENTRIES = List.of(
            // USER module
            new Entry("CREATE_USER", "/api/v1/users", "POST", "USER"),
            new Entry("UPDATE_USER", "/api/v1/users", "PUT", "USER"),
            new Entry("DELETE_USER", "/api/v1/users/{id}", "DELETE", "USER"),
            new Entry("VIEW_USERS", "/api/v1/users", "GET", "USER"),
            new Entry("VIEW_USER", "/api/v1/users/{id}", "GET", "USER"),

            // COMPANY module
            new Entry("CREATE_COMPANY", "/api/v1/companies", "POST", "COMPANY"),
            new Entry("UPDATE_COMPANY", "/api/v1/companies", "PUT", "COMPANY"),
            new Entry("DELETE_COMPANY", "/api/v1/companies/{id}", "DELETE", "COMPANY"),
            new Entry("VIEW_COMPANIES", "/api/v1/companies", "GET", "COMPANY"),
            new Entry("VIEW_COMPANY", "/api/v1/companies/{id}", "GET", "COMPANY"),

            // ROLE module
            new Entry("CREATE_ROLE", "/api/v1/roles", "POST", "ROLE"),
            new Entry("UPDATE_ROLE", "/api/v1/roles", "PUT", "ROLE"),
            new Entry("DELETE_ROLE", "/api/v1/roles/{id}", "DELETE", "ROLE"),
            new Entry("VIEW_ROLES", "/api/v1/roles", "GET", "ROLE"),
            new Entry("VIEW_ROLE", "/api/v1/roles/{id}", "GET", "ROLE"),

            // PERMISSION module
            new Entry("CREATE_PERMISSION", "/api/v1/permissions", "POST", "PERMISSION"),
            new Entry("UPDATE_PERMISSION", "/api/v1/permissions", "PUT", "PERMISSION"),
            new Entry("DELETE_PERMISSION", "/api/v1/permissions/{id}", "DELETE", "PERMISSION"),
            new Entry("VIEW_PERMISSIONS", "/api/v1/permissions", "GET", "PERMISSION"),
            new Entry("VIEW_PERMISSION", "/api/v1/permissions/{id}", "GET", "PERMISSION"),

            // FILE module
            new Entry("UPLOAD_FILE", "/api/v1/files", "POST", "FILE"),

            // ATTENDANCE module
            new Entry("CREATE_ATTENDANCE", "/api/v1/attendances", "POST", "ATTENDANCE"),
            new Entry("UPDATE_ATTENDANCE", "/api/v1/attendances", "PUT", "ATTENDANCE"),
            new Entry("DELETE_ATTENDANCE", "/api/v1/attendances/{id}", "DELETE", "ATTENDANCE"),
            new Entry("VIEW_ATTENDANCES", "/api/v1/attendances", "GET", "ATTENDANCE"),
            new Entry("VIEW_ATTENDANCE", "/api/v1/attendances/{id}", "GET", "ATTENDANCE"),

            // HOLIDAY module
            new Entry("CREATE_HOLIDAY", "/api/v1/holidays", "POST", "HOLIDAY"),
            new Entry("UPDATE_HOLIDAY", "/api/v1/holidays", "PUT", "HOLIDAY"),
            new Entry("DELETE_HOLIDAY", "/api/v1/holidays/{id}", "DELETE", "HOLIDAY"),
            new Entry("VIEW_HOLIDAYS", "/api/v1/holidays", "GET", "HOLIDAY"),
            new Entry("VIEW_HOLIDAY", "/api/v1/holidays/{id}", "GET", "HOLIDAY"),

            // STATISTIC module
            new Entry("RECOMPUTE_STATISTICS", "/api/v1/statistics/attendance/recompute", "POST", "STATISTIC"),
            new Entry("VIEW_MY_ATTENDANCE_STATISTICS", "/api/v1/statistics/attendance/me", "GET", "STATISTIC"),
            new Entry("VIEW_USER_ATTENDANCE_STATISTICS", "/api/v1/statistics/attendance/users/{userId}", "GET",
                    "STATISTIC"),

            // LEAVE_ENTITLEMENT module
            new Entry("CREATE_LEAVE_ENTITLEMENT", "/api/v1/leave-entitlements", "POST", "LEAVE_ENTITLEMENT"),
            new Entry("VIEW_USER_LEAVE_ENTITLEMENTS", "/api/v1/leave-entitlements/users/{userId}", "GET",
                    "LEAVE_ENTITLEMENT"),
            new Entry("VIEW_MY_LEAVE_ENTITLEMENTS", "/api/v1/leave-entitlements/me", "GET",
                    "LEAVE_ENTITLEMENT"),

            // LEAVE_REQUEST module
            new Entry("CREATE_LEAVE_REQUEST", "/api/v1/leave-requests", "POST", "LEAVE_REQUEST"),
            new Entry("VIEW_MY_LEAVE_REQUESTS", "/api/v1/leave-requests/me", "GET", "LEAVE_REQUEST"),
            new Entry("VIEW_LEAVE_REQUESTS", "/api/v1/leave-requests", "GET", "LEAVE_REQUEST"),
            new Entry("CANCEL_LEAVE_REQUEST", "/api/v1/leave-requests/{id}/cancel", "PUT", "LEAVE_REQUEST"),
            new Entry("APPROVE_LEAVE_REQUEST", "/api/v1/leave-requests/{id}/approve", "PUT", "LEAVE_REQUEST"),
            new Entry("REJECT_LEAVE_REQUEST", "/api/v1/leave-requests/{id}/reject", "PUT", "LEAVE_REQUEST"),

            // OVERTIME_REQUEST module
            new Entry("CREATE_OVERTIME_REQUEST", "/api/v1/overtime-requests", "POST", "OVERTIME_REQUEST"),
            new Entry("VIEW_MY_OVERTIME_REQUESTS", "/api/v1/overtime-requests/me", "GET", "OVERTIME_REQUEST"),
            new Entry("VIEW_OVERTIME_REQUESTS", "/api/v1/overtime-requests", "GET", "OVERTIME_REQUEST"),
            new Entry("CANCEL_OVERTIME_REQUEST", "/api/v1/overtime-requests/{id}/cancel", "PUT",
                    "OVERTIME_REQUEST"),
            new Entry("APPROVE_OVERTIME_REQUEST", "/api/v1/overtime-requests/{id}/approve", "PUT",
                    "OVERTIME_REQUEST"),
            new Entry("REJECT_OVERTIME_REQUEST", "/api/v1/overtime-requests/{id}/reject", "PUT",
                    "OVERTIME_REQUEST"));

    /** Role name to permission names (SUPER_ADMIN is handled separately: all permissions). */
    public static final Map<String, List<String>> ROLE_GRANTS = Map.of(
            "HR", List.of(
                    "CREATE_USER", "UPDATE_USER", "VIEW_USERS", "VIEW_USER",
                    "VIEW_COMPANIES", "VIEW_COMPANY",
                    "UPLOAD_FILE",
                    "CREATE_ATTENDANCE", "UPDATE_ATTENDANCE", "DELETE_ATTENDANCE",
                    "VIEW_ATTENDANCES", "VIEW_ATTENDANCE",
                    "CREATE_HOLIDAY", "UPDATE_HOLIDAY", "DELETE_HOLIDAY", "VIEW_HOLIDAYS", "VIEW_HOLIDAY",
                    "RECOMPUTE_STATISTICS",
                    "VIEW_MY_ATTENDANCE_STATISTICS", "VIEW_USER_ATTENDANCE_STATISTICS",
                    "CREATE_LEAVE_ENTITLEMENT", "VIEW_USER_LEAVE_ENTITLEMENTS", "VIEW_MY_LEAVE_ENTITLEMENTS",
                    "CREATE_LEAVE_REQUEST", "VIEW_MY_LEAVE_REQUESTS", "VIEW_LEAVE_REQUESTS",
                    "CANCEL_LEAVE_REQUEST", "APPROVE_LEAVE_REQUEST", "REJECT_LEAVE_REQUEST",
                    "CREATE_OVERTIME_REQUEST", "VIEW_MY_OVERTIME_REQUESTS", "VIEW_OVERTIME_REQUESTS",
                    "CANCEL_OVERTIME_REQUEST", "APPROVE_OVERTIME_REQUEST", "REJECT_OVERTIME_REQUEST"),
            "MANAGER", List.of(
                    "VIEW_USERS", "VIEW_USER",
                    "VIEW_COMPANIES", "VIEW_COMPANY",
                    "VIEW_ROLES", "VIEW_ROLE",
                    "VIEW_ATTENDANCES", "VIEW_ATTENDANCE",
                    "VIEW_HOLIDAYS", "VIEW_HOLIDAY",
                    "VIEW_MY_ATTENDANCE_STATISTICS", "VIEW_USER_ATTENDANCE_STATISTICS",
                    "VIEW_USER_LEAVE_ENTITLEMENTS", "VIEW_MY_LEAVE_ENTITLEMENTS",
                    "CREATE_LEAVE_REQUEST", "VIEW_MY_LEAVE_REQUESTS", "VIEW_LEAVE_REQUESTS",
                    "CANCEL_LEAVE_REQUEST", "APPROVE_LEAVE_REQUEST", "REJECT_LEAVE_REQUEST",
                    "CREATE_OVERTIME_REQUEST", "VIEW_MY_OVERTIME_REQUESTS", "VIEW_OVERTIME_REQUESTS",
                    "CANCEL_OVERTIME_REQUEST", "APPROVE_OVERTIME_REQUEST", "REJECT_OVERTIME_REQUEST"),
            "USER", List.of(
                    "VIEW_USER",
                    "VIEW_COMPANIES", "VIEW_COMPANY",
                    "UPLOAD_FILE",
                    "VIEW_HOLIDAYS", "VIEW_HOLIDAY",
                    "VIEW_MY_ATTENDANCE_STATISTICS",
                    "VIEW_MY_LEAVE_ENTITLEMENTS",
                    "CREATE_LEAVE_REQUEST", "VIEW_MY_LEAVE_REQUESTS", "CANCEL_LEAVE_REQUEST",
                    "CREATE_OVERTIME_REQUEST", "VIEW_MY_OVERTIME_REQUESTS", "CANCEL_OVERTIME_REQUEST"));

    private PermissionCatalog() {
    }
}
