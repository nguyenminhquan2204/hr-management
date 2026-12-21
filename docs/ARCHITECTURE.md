# Architecture

> System design overview. Update only during architecture review sessions.

---

## High-Level Architecture

```
                         ┌─────────────────┐
                         │   Client (SPA)   │
                         └────────┬─────────┘
                                  │ HTTPS
                                  ▼
                         ┌─────────────────┐
                         │   Spring Boot    │
                         │   Application    │
                         └────────┬─────────┘
                                  │
              ┌───────────────────┼───────────────────┐
              ▼                   ▼                    ▼
     ┌────────────────┐  ┌────────────────┐  ┌────────────────┐
     │   Controller   │  │ Security Layer │  │ Exception      │
     │   (REST API)   │  │ (JWT + RBAC)   │  │ Handler        │
     └───────┬────────┘  └────────────────┘  └────────────────┘
             │
             ▼
     ┌────────────────┐
     │   Service      │
     │ (Interface +   │
     │  Impl)         │
     └───────┬────────┘
             │
             ▼
     ┌────────────────┐
     │  Repository    │
     │  (Spring Data) │
     └───────┬────────┘
             │
             ▼
     ┌────────────────┐
     │    MySQL       │
     └────────────────┘
```

---

## Request Flow

### Standard CRUD Request
```
Client
  → [HTTP Request]
  → SecurityFilterChain (JWT validation via oauth2-resource-server)
  → Controller (receive request, validate with @Valid)
  → Service (business logic, entity ↔ DTO conversion)
  → Repository (JPA query)
  → Database
  → Repository (return Entity)
  → Service (convert Entity → Response DTO)
  → Controller (wrap in ApiResponse)
  → [HTTP Response]
  → Client
```

### Authentication Flow
```
1. Login:
   Client → POST /api/v1/auth/login (email + password)
   → AuthController → AuthService
   → AuthenticationManager.authenticate()
   → CustomUserDetailsService.loadUserByUsername() → query DB
   → Password verified (BCrypt)
   → JwtEncoder creates access token + refresh token (lifetimes from jwt.access-token-expiration
     and jwt.refresh-expiration; refresh token is stored as a SHA-256 hash in refresh_tokens)
   → Return tokens to client

2. Authenticated Request:
   Client → [Authorization: Bearer <access_token>]
   → SecurityFilterChain → oauth2ResourceServer
   → JwtDecoder verifies token automatically (HS256)
   → SecurityContext populated with user info
   → Controller → Service → Repository → Response

3. Token Refresh:
   Client → POST /api/v1/auth/refresh (refresh token)
   → Token read from the refresh_token cookie, or from the body as a fallback
   → Validate hash in DB, revoke old token (rotation) → Issue new access + refresh tokens
   → Return new tokens (cookie is set again)
```

### Permission Check Flow
```
   Request arrives with JWT
   → JWT contains: sub (email), userId, roles
   → SecurityConfig: `anyRequest().access(PermissionAuthorizationManager)`
   → The manager caches roleName → permissions (loaded once at startup) and allows the request when
     a permission of one of the user's roles matches the HTTP method and the API path (Ant pattern)
   → No match = 403. Public paths are listed in SecurityConfig WHITELIST
   → The cache is rebuilt only at startup and by PermissionSynchronizer (when app.seed-data=true).
     Role / permission changes made through the API are NOT picked up until a restart.
```

### Check-in / Check-out Flow (API key)
```
   Device → POST /api/v1/attendances/check-in | check-out (header X-API-Key, body: email)
   → ApiKeyAuthenticationFilter (before BearerTokenAuthenticationFilter) grants one authority
   → SecurityConfig requires that authority for these two paths only (no JWT)
   → Key comes from app.attendance.api-key; empty key = endpoints disabled
```

---

## Feature Package Structure

Each business feature is self-contained:

```
feature/
├── auth/                    # Authentication & token management
├── user/                    # User CRUD + profile
├── company/                 # Company CRUD
├── role/                    # Role CRUD + assign permissions
├── permission/              # Permission CRUD + RBAC mapping
├── attendance/              # Daily attendance records + API key check-in / check-out (depends on user)
├── holiday/                 # Public holidays CRUD + WorkCalendar (is a day a working day?), no dependencies
├── statistic/               # Daily attendance summary (end-of-day job), recompute (reads attendance, user, holiday)
├── leave/                   # Annual leave ledger (GRANT / ADJUST) + balance + leave requests (depends on user, holiday; calls statistic only through RecomputeService)
├── overtime/                # Overtime requests + approval flow (depends on user, holiday; calls statistic only through RecomputeService)
├── file/                    # Image upload (avatars, logos), served from /uploads/**
└── dashboard/               # Summary counts (users, companies, roles, permissions)
```

Large features are split into sub-packages (keep each folder to roughly 8 files or fewer). Each sub-package owns its entity, repository, service, controller and `dto/`:

```
feature/leave/
├── entitlement/   # LeaveEntitlement ledger (GRANT / ADJUST) + controller, service, dto/
├── request/       # LeaveRequest, approval flow, validator, specification, query + controller, service, dto/
├── balance/       # LeaveBalance, LeaveBalanceService, LeaveUsageProvider
└── calc/          # LeaveHoursCalculator, LeaveSpan, TimeSlot (pure calculation)

feature/statistic/
├── StatisticController, StatisticService, StatisticServiceImpl, dto/   # read API
└── summary/       # AttendanceDailySummary, repository, DailySummaryService, RecomputeService, SummaryLeaveUsageProvider
    ├── calc/      # DailySummaryCalculator, DailySummaryResult, LeavePlan, LeavePlanFactory, DayLeave, MonthlyTotals
    └── job/       # DailySummaryJob, DailySummaryBatchProcessor

feature/overtime/
├── OvertimeRequest + controller, service, repository, validator, approval policy, specification, dto/
└── OvertimeRequestQuery  # read-only door for statistic (approved hours per user and day)

feature/holiday/
├── Holiday + controller, service, repository, dto/
└── calendar/      # WorkCalendar, WorkCalendarImpl
```

### Config Package Structure

```
config/              # Spring beans: SecurityConfig, JwtConfig, OpenAPIConfig, WebMvcConfig, JpaAuditingConfig, ClockConfig, ScheduledTasks
├── properties/      # @ConfigurationProperties (Attendance, Leave, FileUpload) + DayOfWeekConverter
└── seed/            # DatabaseSeeder, PermissionCatalog, PermissionSynchronizer
```

### Feature Dependencies

```
permission  ← (no dependencies)
     ↑
   role     ← permission (ManyToMany: role has permissions)
     ↑
   user     ← role (ManyToMany: user has roles)
     │
     └──── ← company (ManyToOne: user belongs to company)
             company ← (no dependencies)

auth        ← user (authenticate, generate token)

attendance  ← user (ManyToOne: attendance belongs to user)

holiday     ← (no dependencies; WorkCalendar reads AttendanceProperties from config)

statistic   ← attendance, user, holiday (reads them; writes only its own table)
leave       ← user (ManyToOne), holiday (WorkCalendar), statistic (RecomputeService interface only: recompute after a new ledger line or a decided request)
statistic   ← leave (StatisticServiceImpl calls LeaveBalanceService and LeaveRequestQuery; the batch processor reads approved requests through LeaveRequestQuery; SummaryLeaveUsageProvider implements the leave-owned LeaveUsageProvider)
overtime    ← user (ManyToOne), holiday (WorkCalendar), statistic (RecomputeService interface only: recompute the day after a decided request)
statistic   ← overtime (the batch processor reads approved hours through OvertimeRequestQuery)
attendance  ← statistic (AttendanceServiceImpl calls the RecomputeService interface after HR edits a past day)

Reverse links found in code (circular, see PROJECT-STATUS Deferred Issues):
user        ← attendance (UserServiceImpl.delete uses AttendanceRepository.softDeleteAllByUserId)
user        ← auth       (UserServiceImpl.delete uses RefreshTokenRepository.revokeAllByUserId)
company     ← user       (CompanyServiceImpl.delete uses UserRepository.clearCompany)

dashboard   ← user, company, role, permission (read-only counts)
file        ← (no dependencies; stores files on local disk, see ADR-002)
```

Dependency rules:
- `permission` and `company` are independent — no dependencies on other features
- `role` depends on `permission`
- `user` depends on `role` and `company`
- `auth` depends on `user`
- `attendance` depends on `user`
- `holiday` has no feature dependencies (ADR-005)
- `statistic` reads `attendance` (repository), `user` (repository) and `holiday` (`WorkCalendar`). `attendance` calls back only through `RecomputeService`. This is a package cycle on purpose (ADR-005, section 8): there is no bean cycle, because `statistic` injects `AttendanceRepository`, not `AttendanceService`
- `leave` depends on `user` and on the `RecomputeService` interface of `statistic`. `statistic` depends on `leave` through `LeaveBalanceService`. `leave` never reads the statistic repository: the "used leave" number comes through `LeaveUsageProvider` (owned by `leave`, implemented in `statistic`). Package cycle on purpose like `attendance`, no bean cycle
- Overtime requests (phase 6): same shape as leave. `statistic` reads approved overtime only through `OvertimeRequestQuery` (plain hours per user and day). `overtime` has its own `OvertimeApprovalPolicy` (same rule as leave, plus the 400 on a self-decision). Overtime is added by `DailySummaryCalculator` on any day type
- Leave requests (phase 5): `statistic` reads approved requests only through `LeaveRequestQuery` (plain `LeaveSpan` values, never the entity or repository). `leave` also uses `WorkCalendar` (holiday) and `AttendanceProperties`. Who may approve is a service rule (`LeaveApprovalPolicy`), because RBAC only checks the path
- **No circular dependencies allowed.** Current code breaks this: `user` also uses the `attendance` and `auth` repositories, and `company` uses `UserRepository` (see above)

---

## Cross-Cutting Concerns

### Security
- JWT via Spring Security's oauth2-resource-server. One custom filter: `ApiKeyAuthenticationFilter` (check-in / check-out only)
- Algorithm: HS256 (symmetric secret key, `jwt.secret`; PROJECT-RULES.md still says HS512)
- Access token claims: `sub` (email), `userId`, `roles` (`ROLE_<name>` list). `JwtConfig` maps `roles` to authorities with no prefix
- Public paths (`SecurityConfig` WHITELIST): Swagger / OpenAPI, `/auth/login|register|refresh|me|logout`, `/dashboard`, `/uploads/**`
- Access token and refresh token lifetimes come from `jwt.access-token-expiration` / `jwt.refresh-expiration`
  (example config: access token about 1000 days for development, refresh token 7 days; shorten for production)
- Secret key loaded from environment variable, never hardcoded
- Permission-based authorization: each Permission maps an API path + HTTP method to roles (see ADR-003).
  The permission cache is loaded at startup (`PermissionAuthorizationManager.loadCache()`)
- Refresh token cookie: HttpOnly, Secure, SameSite=Lax, path `/api/v1/auth`, Max-Age 3 days (token lifetime is `jwt.refresh-expiration`)
- 401 / 403 JSON bodies come from the entry point and access denied handler in `SecurityConfig`

### Exception Handling
- `GlobalExceptionHandler` (`@RestControllerAdvice`) catches all exceptions
- All responses use `ApiResponse<T>` wrapper (`statusCode`, `message`, `data` or `error` / `details`; null fields are omitted), including errors
- Handled: custom exceptions (404, 409, 400, 401), `BadCredentialsException`, validation (400 with `details`), `DataIntegrityViolationException` (409), unreadable body, bad param type, wrong method (405), catch-all 500
- Exceptions do not extend a shared `AppException` (PROJECT-RULES.md section 9 expects one)
- No stack traces or SQL errors exposed to client
- Message text is translated, see "Multi-language (i18n)" below

### Multi-language (i18n)
- Decision: `docs/decisions/006-i18n-strategy.md`. Languages: `en` (default), `vi`. Chosen by the `Accept-Language` header
- `config/i18n/I18nConfig`: `MessageSource` (files `messages.properties`, `messages_vi.properties`), `AcceptHeaderLocaleResolver`, and the MVC validator that reads the same files
- `config/i18n/Messages`: the one helper to translate a key. `get(key, args)` inside MVC, `get(request, key, args)` in filters and security handlers (they run before `DispatcherServlet`, so the language is not set yet)
- Exceptions carry a key, not a sentence: `new InvalidRequestException(LocalizedMessage.of("error.x", arg))` (also `ConflictException`, `InvalidTokenException`, `FileUploadException`, `LocalizedAccessDeniedException`). The plain `String` constructors still exist and are not translated
- `ResourceNotFoundException` / `DuplicateResourceException`: the handler translates the resource and field names (`resource.user`, `field.email`)
- DTO validation: `message = "{validation.xxx}"`. Success messages: `messages.get("success.<area>.<action>")` in the controller
- Not translated on purpose: logs, DB data (role and permission names), startup config errors (`*Properties`, `DatabaseSeeder`)
- Every controller passes `messages.get(...)` to `ApiResponse.success / created`. The default texts inside `ApiResponse` ("Success", "Created successfully") are not used by any controller
- Guard: `MessageKeyUsageTest` reads the source and fails on a sentence in code, a key missing in `messages.properties`, or an unused key
- Not translated: the `error` label of an error body ("Not Found", "Bad Request"), it is a stable code for clients

### Audit Fields
- Business entities extend `BaseEntity`: `createdAt`, `updatedAt`, `createdBy`, `updatedBy`,
  `deletedAt`, `deletedBy` (see `docs/DATABASE.md`, "Audit Columns")
- Filled by Spring Data JPA auditing (`JpaAuditingConfig`); the auditor is the user id from the JWT `userId` claim (`SecurityUtil.getCurrentUserId()`, NULL when no user)
- Delete is a soft delete: `deletedAt` is set and `@SQLRestriction` hides the row
- Timestamps use `Instant` type; not applied to `refresh_tokens` and join tables

### DTO Strategy
- Request/Response DTOs are Java Records
- Entity never exposed outside Service layer
- Response DTO has `static fromEntity()` factory method
- Feature-specific DTOs live inside feature's `dto/` sub-package

---

## Scalability Notes

### Current Design (MVP)
- Single Spring Boot instance
- Single MySQL database
- Stateless JWT — no server-side session storage
- Suitable for: < 10k users, single region deployment

### Future Considerations (not implemented yet)
- Horizontal scaling: stateless design already supports multiple instances behind load balancer
- Caching: Spring Cache + Redis for frequently accessed data (roles, permissions)
- File storage: uploads now use local disk (ADR-002); move to external storage (S3) with presigned URLs if you scale out
- Search: dynamic filters use JPA Specification (ADR-004, only users so far); consider Elasticsearch if full-text search is needed