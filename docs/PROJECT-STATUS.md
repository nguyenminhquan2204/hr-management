# Project Status

> Last updated: 2026-12-14 | By: @dev | Session: #11
>
> AI: update this file at the end of every session when asked.
> Follow this exact format. Keep it concise — under 80 lines.

---

## Completed
- ✅ Phases 0 to 3 (foundation, Permission, Company, Role, User): see [PROJECT-STATUS-ARCHIVE.md](PROJECT-STATUS-ARCHIVE.md)
- ✅ Verified in code (2026-12-11): Auth (login, register, refresh, logout, me), RefreshToken (SHA-256 hash), File upload, RBAC (`PermissionAuthorizationManager`), Dashboard, User filter (JPA Specification), pagination on all lists
- ✅ Attendance CRUD + check-in / check-out by API key (`ApiKeyAuthenticationFilter`) + CONTEXT.md
- ✅ `PermissionCatalog` (43 permissions) + `PermissionSynchronizer`: adds missing permissions to an existing DB when `app.seed-data=true`
- ✅ Audit fields + soft delete: `BaseEntity` on users, companies, roles, permissions, attendances; `*_by` = user id from JWT `userId`; 409 handler for `DataIntegrityViolationException`
- ✅ Tests: full run 2026-12-14 on `feat/leave-requests` (phase 5): 458 tests, 4 failures, the same 4 as before (3 `AuthControllerTest`, 1 `AttendanceCheckInControllerTest.checkIn_afterSoftDelete_returns200`), all older than phase 1
- ✅ Docs re-synced with code (2026-12-11, 2 passes): API_SPEC, DATABASE, ARCHITECTURE, CONTEXT.md of 7 features (`dashboard` has none, counts only)

## In Progress
- ADR-005 attendance statistics (plan: `docs/decisions/005-implementation-phases.md`). Phases 0 to 4 merged (phase 4 = PR #13). Phase 5 (leave requests: `/api/v1/leave-requests` create, me, list, approve, reject, cancel; `LeaveHoursCalculator`; leave-aware `DailySummaryCalculator` with `LeavePlan`; `paidLeaveHours` and `leaveRequestCount` in statistics; docs and `CONTEXT.md` updated) coded on branch `feat/leave-requests` (from `main`), new tests pass, not committed or merged. Phase 6 (overtime requests) next.

## Deferred Issues
- **[P1]** `/dashboard`, `/auth/me`, `/auth/logout` are in the SecurityConfig WHITELIST (permitAll). Dashboard counts are public. Confirm intent. `/uploads/**` is public too.
- **[P2]** Attendance: only `ON_LEAVE` is kept from a request; explicit `PRESENT` / `LATE` / `ABSENT` is overwritten (`applyTimesAndStatus`). Old docs said an explicit status wins.
- **[P2]** RBAC cache loads at startup and in `PermissionSynchronizer` only. Role or permission changes through the API need a restart.
- **[P2]** `application-test.yml` and `application-test.example.yaml` define `jwt.expiration`, code reads `jwt.access-token-expiration` (test context may fail). Test `ddl-auto` is `update`, rules say `create-drop`.
- **[P2]** `ScheduledTasks.cleanupExpiredRefreshTokens` has `@Scheduled` commented out (`@EnableScheduling` is on): expired tokens are never purged.
- **[P2]** Circular feature dependencies: `UserServiceImpl` uses `AttendanceRepository` and `RefreshTokenRepository`, while `attendance` and `auth` use `user`. `CompanyServiceImpl` uses `UserRepository` while `user` uses `company`. ARCHITECTURE says none allowed.
- **[P2]** `ApiResponse` is a class without `timestamp`, validation errors use `details`; PROJECT-RULES section 5 says a record with `timestamp`. Exceptions do not extend `AppException` (rules section 9).
- **[P2]** Docs say HS512 (PROJECT-RULES.md), `JwtConfig` uses HS256. Cookie `Max-Age` is 3 days, refresh token lives 7 days.
- **[P2]** Example config sets the access token to about 1000 days. Shorten before production.
- **[P2]** `logout` with an unknown cookie token returns 401 and keeps the cookie. Missing `file` / `folder` on `POST /files`, and `/auth/me` without a token, end in the catch-all handler: 500 (read from code, not run).
- **[P2]** `SecurityConfig` and `ApiKeyAuthenticationFilter` import `com.fasterxml.jackson.databind.ObjectMapper`; Spring Boot 4 rule says `tools.jackson`. Not verified by a build.
- **[P3]** `module` field has no enum validation. CORS allows a placeholder origin `https://yourdomain.com`.
- **[P3]** Password length differs: register 8-100, `POST /users` min 6.
- **[P3]** `DatabaseSeeder` comment says "Permissions (21 records)", `PermissionCatalog` has 43 entries.
- **[P3]** `Permission.method` accepts any string (only `@NotBlank`), not limited to real HTTP methods.
- **[P3]** `DatabaseSeeder` writes the seeded users' default password to the log (`log.info`). Dev only (`app.seed-data`).
- **[P3]** Leave requests (ADR-005 N8): a SUPER_ADMIN's request needs another SUPER_ADMIN. With one only, it can never be decided. A LATE or EARLY-LEAVE flag still counts on a day with a half-day leave (rule 3.5 says counted on their own).
- **[P3]** No env variable is defined for `app.attendance.api-key` or `jwt.secret` (config files hold `edit this`).

## Warnings
- ⚠️ **Soft delete:** unique keys still count deleted rows (re-using a deleted email/name returns 409).
  `repository.deleteAll()` in tests is now a soft delete: use `TestDataFactory.deleteAllData()`.
- ⚠️ Attendance has a unique (user, work_date) key: only one record per user per day.
- ⚠️ `AuthControllerTest` has 3 failing tests (`getMe_noPermission_returns403`, `getMe_withoutToken_returns401`,
  `logout_noPermission_returns403`), still failing on 2026-12-14 (cause: `/auth/me` and `/auth/logout` are public, see P1).
- ⚠️ **Spring Boot 4 / Jackson 3**: use `tools.jackson.databind.ObjectMapper` in tests.
- ⚠️ **Spring Boot 4 / MockMvc**: `@AutoConfigureMockMvc` is in `org.springframework.boot.webmvc.test.autoconfigure`.
- ⚠️ Integration tests need MySQL at `localhost:3306` (H2 is banned). Attendance integration tests were never run.

## Next Tasks
0. Commit, push and merge `feat/leave-requests`, then ADR-005 phase 6 (overtime requests, same approval rule)
1. **[P1]** Decide on the public endpoints (dashboard, auth/me, auth/logout) and fix SecurityConfig or docs
2. **[P2]** Decide attendance status rule (honor explicit status or not)
3. **[P2]** Reload the RBAC cache after role / permission changes
4. **[P2]** Fix test config key, then run the full test suite with MySQL up
5. **[P2]** Enable the refresh token cleanup job (`@Scheduled`)
6. **[P3]** Filters (ADR-004) for attendances, companies, roles, permissions

## Milestones

- [x] Phase 0 to 3: Foundation, Permission, Company, Role, User (done, see archive)

### Phase 4 to 7 (Auth, Refresh Token, File Upload, RBAC)
- [x] CustomUserDetailsService, login, register, me
- [x] RefreshToken entity, refresh, logout (ADR-001)
- [x] StorageService + POST /files (ADR-002)
- [x] Permission-based authorization in SecurityFilterChain (ADR-003)
- [~] 401/403 tests: `ApiKeyAuthenticationFilterTest` and controller tests exist, results not verified

### Phase 8 — Polish
- [x] Pagination + sorting for all list endpoints
- [~] Search / filter: users done (ADR-004), other modules not yet
- [ ] Scheduled job: cleanup expired refresh tokens (code exists, not scheduled)
- [ ] Full review (/review-pr) + final docs update
