# Attendance Module

Daily attendance records. Standard CRUD for HR/Admin. Endpoints: `/api/v1/attendances`.

## Rules
- One active record per user per day: one per `(user_id, work_date)` among non-deleted rows. Duplicate create returns 409.
- `userId` and `workDate` are set on create only. Update changes times and status.
- `checkOutTime` requires `checkInTime` and must not be before it (`InvalidRequestException`, 400).
- Status is derived from `checkInTime` (`applyTimesAndStatus`): no check-in = `ABSENT`,
  after `app.attendance.work-start-time` (default 09:00) = `LATE`, else `PRESENT`.
  Only `ON_LEAVE` is kept from the request. An explicit `PRESENT` / `LATE` / `ABSENT` is ignored (re-derived).
- HR create / update / delete of a PAST day also refreshes that day's statistics through `RecomputeService` (statistic module, same transaction). Today is left to the end-of-day job.
- Delete is a soft delete (`softDelete`). Deleting a user soft deletes their attendances.
- Times are `LocalDate` / `LocalTime` (no time zone). Server local time is assumed.

## Check-in / check-out
- `POST /check-in` and `/check-out`: body `{ "email": "..." }`, header `X-API-Key`. No JWT, no RBAC permission.
- Auth: `security/ApiKeyAuthenticationFilter` (constant-time compare, fails closed when no key is set).
  It only handles these two POST paths and grants authority `ROLE_ATTENDANCE_DEVICE`;
  `SecurityConfig` requires that authority for them. The key cannot open any other endpoint.
- Key: `app.attendance.api-key` (app config, default empty; the repo defines no environment variable for it). Empty = endpoints disabled (always 401).
- Date and time come from the injected `Clock` (`config/ClockConfig`), so tests can fix the time.
- Check-in can repeat: it overwrites `checkInTime`, clears `checkOutTime` and re-derives status. It rejects
  `ON_LEAVE` days (400). Check-out needs today's check-in and can repeat: it overwrites `checkOutTime`.
- Soft-deleted record: left untouched. Check-in (and HR create) inserts a new record. This works
  because uniqueness is a functional unique index that ignores deleted rows (not an entity column).
  Apply the SQL in DATABASE.md on every existing DB.
- Security trade-off: anyone holding the key can check in as any email. Keep the key on a trusted
  device or server, never in browser code that employees can read. Rotate it if it leaks.

## Dependencies
- `user` (ManyToOne LAZY). `AttendanceRepository` overrides `findById` and `findAll(Pageable)` with
  `@EntityGraph("user")` so the response can read the user name without N+1 queries.
- `AttendanceProperties` (config) holds the work start time.
- `statistic.summary.RecomputeService` (interface): called after HR create / update / delete. `AttendanceRepository` is also read by the statistic module.

## RBAC
Permissions live in `config/seed/PermissionCatalog`. `DatabaseSeeder` seeds a fresh DB; on an existing DB
`PermissionSynchronizer` adds missing ones and grants them to default roles (needs `app.seed-data=true`). SUPER_ADMIN and HR: full CRUD.
MANAGER: view only. USER: none. Check-in/out do not use RBAC (API key).

## Not built yet
- Filters (user, date range, status) with JPA Specification (ADR-004)
- Honoring an explicit `PRESENT` / `LATE` / `ABSENT` from HR (needs a decision)
- Update of `workDate` or `userId`

- **Messages (ADR-006)**: errors use `LocalizedMessage` keys, success and validation texts are keys too. Add new texts to `messages.properties` and `messages_vi.properties` (PROJECT-RULES section 19).
