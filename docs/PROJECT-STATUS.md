# Project Status

> Last updated: 2026-12-17 | By: @dev | Session: #13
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
- ✅ Merged to `main` (checked in git 2026-12-17): ADR-005 phase 5 leave requests (PR #14), split of leave / statistic summary / holiday into sub-packages (PR #15), Dockerfile + `docker-compose.prod.yml` (PR #16)
- ✅ ADR-005 phase 6 overtime requests coded on `feat/overtime-requests` (not committed): `feature/overtime/` (CONTEXT.md), 6 endpoints, `OVERTIME_REQUEST` permissions (catalog now 49), `OvertimeRequestQuery` for statistic, OT added on any day type, `overtimeHours` in statistics no longer null. Docs synced
- ✅ Tests: full run 2026-12-17 on `feat/overtime-requests`: 507 tests, 6 failures, all old (3 `AuthControllerTest`, 1 `AttendanceCheckInControllerTest.checkIn_afterSoftDelete_returns200`, 2 leave self-decision: `LeaveApprovalPolicyTest.selfDecision_isBadRequest`, `LeaveRequestFlowTest.approve_ownRequest_returns400`). All new overtime tests pass
- ✅ Docs re-synced with code (2026-12-11, 2 passes): API_SPEC, DATABASE, ARCHITECTURE, CONTEXT.md of 7 features (`dashboard` has none, counts only)

## In Progress
- ADR-005 phase 6 (overtime): coded and tested on branch `feat/overtime-requests`, not committed. Next: review, commit, push, merge. Then phase 7 (finish: perf check with 5,000 users, dependency review, `/review-pr`).
- i18n (ADR-006): merged to `main` (PR #17, #18). Phases 1 to 5 of ADR-006 were not re-checked against code this session.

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
- **[P2]** `LeaveApprovalPolicy.checkCanDecide`: the self-decision check is commented out, so `LeaveApprovalPolicyTest.selfDecision_isBadRequest` fails (also on clean `main`, 2026-12-17). Restore it or change the rule and test.
- **[P3]** `DailySummaryBatchProcessor` has 7 constructor parameters (rules say fewer than 7). Split when it grows again.
- **[P3]** Leave requests (ADR-005 N8): a SUPER_ADMIN's request needs another SUPER_ADMIN. With one only, it can never be decided. A LATE or EARLY-LEAVE flag still counts on a day with a half-day leave (rule 3.5 says counted on their own).
- **[P2]** No env variable is defined for `app.attendance.api-key` or `jwt.secret` (config files hold `edit this`). Raised from P3: `docker-compose.prod.yml` now exists, check how it passes secrets.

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
0. Merge phase 6, then ADR-005 phase 7 (finish)
1. **[P1]** Decide on the public endpoints (dashboard, auth/me, auth/logout) and fix SecurityConfig or docs
1b. **[P2]** Move `jwt.secret` and the attendance API key to env variables for prod; shorten the access token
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
