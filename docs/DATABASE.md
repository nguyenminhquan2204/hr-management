# Database Schema

> MySQL database design for HR Management System.
> Update this file whenever schema changes.

---

## Entity Relationship Diagram

```
┌──────────────┐       ┌──────────────────┐       ┌──────────────┐
│  companies   │       │      users       │       │    roles     │
├──────────────┤       ├──────────────────┤       ├──────────────┤
│ id (PK)      │       │ id (PK)          │       │ id (PK)      │
│ name (UNIQ)  │◄──────│ company_id (FK)  │       │ name (UNIQ)  │
│ description  │  1:N  │ name             │       │ description  │
│ address      │       │ email (UNIQUE)   │  N:M  │ + audit cols │
│ logo         │       │ password         │◄─────►└──────┬───────┘
│ + audit cols │       │ age              │              │
└──────────────┘       │ address          │              │ N:M
                       │ gender           │       ┌──────┴───────┐
                       │ avatar           │       │ permissions  │
                       │ + audit cols     │       ├──────────────┤
                       └───┬──────────┬───┘       │ id (PK)      │
                           │ 1:N      │ 1:N       │ name         │
          ┌────────────────┴───┐  ┌───┴────────┐  │ api_path     │
          │  refresh_tokens    │  │attendances │  │ method       │
          ├────────────────────┤  ├────────────┤  │ module       │
          │ id (PK)            │  │ id (PK)    │  │ + audit cols │
          │ token (UNIQUE)     │  │ user_id(FK)│  │ UNIQUE(api_  │
          │ user_id (FK)       │  │ work_date  │  │  path,method)│
          │ expires_at         │  │ check_in_  │  └──────────────┘
          │ revoked            │  │  time      │
          │ device_info        │  │ check_out_ │  ┌────────────┐  ┌─────────────────┐
          │ ip_address         │  │  time      │  │ user_role  │  │ permission_role │
          │ created_at         │  │ status     │  ├────────────┤  ├─────────────────┤
          └────────────────────┘  │ + audit    │  │ user_id    │  │ permission_id   │
                                  │ UNIQUE(user│  │ role_id    │  │ role_id         │
                                  │ ,work_date)│  └────────────┘  └─────────────────┘
                                  └────────────┘

┌────────────────────┐
│     holidays       │   Standalone: no foreign keys (ADR-005).
├────────────────────┤   WorkCalendar reads it to decide if a day is a working day.
│ id (PK)            │
│ holiday_date       │   One active row per date (checked in the service).
│ name               │
│ + audit cols       │
└────────────────────┘

┌─────────────────────────────┐
│ attendance_daily_summaries  │   Written by the end-of-day job (derived data,
├─────────────────────────────┤   no audit columns, no soft delete).
│ id (PK)                     │
│ user_id (FK) ──► users      │   N:1
│ work_date                   │
│ day_type                    │   WORKDAY / WEEKEND / HOLIDAY
│ worked_hours                │
│ overtime_hours              │
│ paid_leave_hours            │
│ unpaid_leave_hours          │
│ is_late / is_early_leave /  │
│ is_incomplete               │
│ computed_at                 │
│ UNIQUE(user_id, work_date)  │
└─────────────────────────────┘

┌─────────────────────────────┐
│ leave_entitlements          │   Annual leave ledger: lines are only added.
├─────────────────────────────┤
│ id (PK)                     │
│ user_id (FK) ──► users      │   N:1
│ leave_year                  │
│ kind                        │   GRANT / ADJUST
│ hours                       │   ADJUST can be negative
│ note                        │   Required for ADJUST
│ + audit cols                │   created_by = who made the change
└─────────────────────────────┘

┌─────────────────────────────┐
│ leave_requests              │   Leave requests: only the status changes.
├─────────────────────────────┤
│ id (PK)                     │
│ user_id (FK) ──► users      │   N:1
│ type                        │   PAID / UNPAID
│ duration_type               │   FULL_DAY / HALF_DAY / RANGE
│ from_date / to_date         │
│ half_day_session            │   HALF_DAY only
│ from_time / to_time         │   RANGE only
│ status                      │   PENDING / APPROVED / REJECTED / CANCELLED
│ reason                      │
│ decided_by / decided_at     │
│ + audit cols                │
└─────────────────────────────┘

┌─────────────────────────────┐
│ overtime_requests           │   Overtime requests: only the status changes.
├─────────────────────────────┤
│ id (PK)                     │
│ user_id (FK) ──► users      │   N:1
│ work_date                   │
│ start_time / end_time       │
│ status                      │   PENDING / APPROVED / REJECTED / CANCELLED
│ reason                      │
│ decided_by / decided_at     │
│ + audit cols                │
└─────────────────────────────┘
```

`+ audit cols` = created_at/by, updated_at/by, deleted_at/by (see "Audit Columns").

---

## Tables

> `created_at` / `updated_at` in the tables below are replaced by the shared audit columns
> (see "Audit Columns") for users, companies, roles, permissions, attendances and holidays.

### users

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| name | VARCHAR(255) | NULLABLE (validated in DTO) | Full name |
| email | VARCHAR(255) | NOT NULL, UNIQUE | Login email |
| password | VARCHAR(255) | NULLABLE (validated in DTO) | BCrypt hash |
| age | INT | NULLABLE | |
| address | VARCHAR(255) | NULLABLE | |
| gender | VARCHAR(255) | NULLABLE | `@Enumerated(STRING)`: MALE, FEMALE, OTHER (no `length` set) |
| avatar | VARCHAR(255) | NULLABLE | Avatar image path/URL |
| company_id | BIGINT | FK → companies(id), NULLABLE | Employee's company |
| (audit columns) | | | See "Audit Columns" below |

Indexes:
- `UNIQUE` on `email` (from `@Column(unique = true)`)
- The FK on `company_id` gets an index from MySQL automatically. No other explicit indexes are declared in the entity.

Column sizes come from JPA defaults (VARCHAR(255)) unless the entity sets `length`.

### companies

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| name | VARCHAR(255) | NOT NULL, UNIQUE | Company name |
| description | TEXT | NULLABLE | |
| address | VARCHAR(500) | NULLABLE | |
| logo | VARCHAR(500) | NULLABLE | Logo file name (see POST /files) |
| (audit columns) | | | See "Audit Columns" below |

### roles

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| name | VARCHAR(100) | NOT NULL, UNIQUE | e.g. SUPER_ADMIN, HR, MANAGER, USER |
| description | VARCHAR(255) | NULLABLE | |
| (audit columns) | | | See "Audit Columns" below |

### permissions

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| name | VARCHAR(255) | NULLABLE (validated in DTO) | e.g. CREATE_USER, DELETE_USER |
| api_path | VARCHAR(255) | NULLABLE (validated in DTO) | e.g. /api/v1/users, `/api/v1/users/{id}` |
| method | VARCHAR(255) | NULLABLE (validated in DTO) | GET, POST, PUT, DELETE |
| module | VARCHAR(255) | NULLABLE (validated in DTO) | e.g. USER, COMPANY, ROLE |
| (audit columns) | | | See "Audit Columns" below |

Indexes:
- `UNIQUE (api_path, method)`

### attendances

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| user_id | BIGINT | FK → users(id), NOT NULL | Employee (lazy ManyToOne) |
| work_date | DATE | NOT NULL | Day of work |
| check_in_time | TIME | NULLABLE | Server clock for check-in endpoint, or set by HR |
| check_out_time | TIME | NULLABLE | Needs check_in_time, not before it |
| status | VARCHAR(20) | NOT NULL | `@Enumerated(STRING)`: PRESENT, LATE, ABSENT, ON_LEAVE |
| (audit columns) | | | See "Audit Columns" below |

Indexes:
- `UNIQUE uk_attendances_user_date ON attendances(user_id, work_date)`: one record per user per day (this also blocks a second check-in or check-out pair on the same day)

### holidays

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| holiday_date | DATE | NOT NULL | One whole day (no half days) |
| name | VARCHAR(255) | NOT NULL | e.g. "National Day" |
| (audit columns) | | | See "Audit Columns" below |

- One active holiday per date: checked in `HolidayServiceImpl` (409). The entity has no unique constraint, because
  unique keys would count soft-deleted rows. To back the check up in MySQL 8, apply once on each DB:
  `CREATE UNIQUE INDEX uk_holidays_active_date ON holidays ((CASE WHEN deleted_at IS NULL THEN holiday_date END));`
  (not applied by Hibernate, not verified on a real DB).

### attendance_daily_summaries

One row per user per day, written by the end-of-day job (`DailySummaryJob`) and by `POST /statistics/attendance/recompute`.
All durations are in **working hours** (DOUBLE, rounded to 4 decimals).

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| user_id | BIGINT | FK → users(id), NOT NULL | Lazy ManyToOne |
| work_date | DATE | NOT NULL | |
| day_type | VARCHAR(20) | NOT NULL | `@Enumerated(STRING)`: WORKDAY, WEEKEND, HOLIDAY (HOLIDAY wins over WEEKEND) |
| worked_hours | DOUBLE | NOT NULL | Time inside the shift minus the break; needs both check-in and check-out |
| overtime_hours | DOUBLE | NOT NULL | Hours of APPROVED overtime requests of that day (any day type) |
| paid_leave_hours | DOUBLE | NOT NULL | Paid leave really taken from the balance (approved PAID requests, cut by the balance) |
| unpaid_leave_hours | DOUBLE | NOT NULL | Approved UNPAID leave, plus PAID leave above the balance, plus missing hours no request covers |
| is_late | BOOLEAN | NOT NULL | Check-in after the shift start (working days only) |
| is_early_leave | BOOLEAN | NOT NULL | Check-out before the shift end (working days only) |
| is_incomplete | BOOLEAN | NOT NULL | Only one of check-in / check-out, or check-out before check-in |
| computed_at | DATETIME(6) | NOT NULL | Last time this row was computed |

Indexes:
- `UNIQUE uk_daily_summary_user_date ON attendance_daily_summaries(user_id, work_date)`

- Derived data: it can be recomputed at any time, so it does NOT extend `BaseEntity` (same kind of exception as `refresh_tokens`). Rows are overwritten (upsert), never soft-deleted.
- No row for days before the user's account was created, and none for users that are soft-deleted.
- Old rows stay when a user is soft-deleted. Tests must delete this table before `users` (foreign key).

### leave_entitlements

Annual leave ledger (ADR-005 phase 4). Lines are only added: there is no update or delete API. All values are **working hours**.

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| user_id | BIGINT | FK → users(id), NOT NULL | Lazy ManyToOne |
| leave_year | INT | NOT NULL | Calendar year. Named `leave_year`, not `year`, to stay clear of the SQL function name |
| kind | VARCHAR(20) | NOT NULL | `@Enumerated(STRING)`: GRANT (positive), ADJUST (any non-zero value, needs a note in the service) |
| hours | DOUBLE | NOT NULL | GRANT is greater than 0. ADJUST can be negative |
| note | VARCHAR(255) | NULLABLE | Required for ADJUST (checked in the service) |
| (audit columns) | | | See "Audit Columns" below |

Indexes:
- `idx_leave_entitlements_user_year ON leave_entitlements(user_id, leave_year)`

- Balance of a year = (sum of GRANT lines, or `app.leave.annual-hours` when the year has none) + sum of ADJUST lines - used.
  `used` = sum of `paid_leave_hours` of the year in `attendance_daily_summaries` (filled from approved PAID leave requests). Not stored, not carried to the next year.

### leave_requests

Leave requests (ADR-005 phase 5). Extends `BaseEntity` (audit + soft delete). Dates and times never change after creation, only `status` does.

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| user_id | BIGINT | FK → users(id), NOT NULL | Who takes the leave. Lazy ManyToOne |
| type | VARCHAR(20) | NOT NULL | `@Enumerated(STRING)`: PAID, UNPAID |
| duration_type | VARCHAR(20) | NOT NULL | FULL_DAY, HALF_DAY, RANGE |
| from_date | DATE | NOT NULL | First day |
| to_date | DATE | NOT NULL | Last day. Not before `from_date`. Equal to `from_date` for HALF_DAY |
| half_day_session | VARCHAR(20) | NULLABLE | MORNING or AFTERNOON, only for HALF_DAY |
| from_time | TIME | NULLABLE | Start time on `from_date`, only for RANGE |
| to_time | TIME | NULLABLE | End time on `to_date`, only for RANGE |
| status | VARCHAR(20) | NOT NULL | PENDING, APPROVED, REJECTED, CANCELLED |
| reason | VARCHAR(500) | NULLABLE | |
| decided_by | BIGINT | NULLABLE | Id of the user who approved or rejected (not a foreign key) |
| decided_at | DATETIME(6) | NULLABLE | When it was decided |
| (audit columns) | | | See "Audit Columns" below. `created_at` is the month used for `leaveRequestCount` |

Indexes:
- `idx_leave_requests_user_dates ON leave_requests(user_id, from_date, to_date)`
- `idx_leave_requests_user_created ON leave_requests(user_id, created_at)`

- Hours are not stored: they are worked out from the dates, times and the calendar (`LeaveHoursCalculator`), so a holiday added later is respected.
- Only `APPROVED` rows reach `attendance_daily_summaries`.
- Tests must delete this table before `users` (foreign key).

### overtime_requests

Overtime requests (ADR-005 phase 6). Extends `BaseEntity` (audit + soft delete). The day and the times never change after creation, only `status` does.

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| user_id | BIGINT | FK → users(id), NOT NULL | Who works the extra hours. Lazy ManyToOne |
| work_date | DATE | NOT NULL | The day of the overtime (also a weekend or a holiday) |
| start_time | TIME | NOT NULL | On a working day: not before `app.attendance.work-end-time` |
| end_time | TIME | NOT NULL | After `start_time`, same day |
| status | VARCHAR(20) | NOT NULL | PENDING, APPROVED, REJECTED, CANCELLED |
| reason | VARCHAR(500) | NULLABLE | |
| decided_by | BIGINT | NULLABLE | Id of the user who approved or rejected (not a foreign key) |
| decided_at | DATETIME(6) | NULLABLE | When it was decided |
| (audit columns) | | | See "Audit Columns" below |

Indexes:
- `idx_overtime_requests_user_date ON overtime_requests(user_id, work_date)`

- Hours are not stored: `end_time - start_time` (`OvertimeRequest.hours()`).
- Only `APPROVED` rows reach `attendance_daily_summaries.overtime_hours` (several rows of one day are added up).
- Tests must delete this table before `users` (foreign key).

### user_role (Join Table)

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| user_id | BIGINT | FK → users(id), NOT NULL | |
| role_id | BIGINT | FK → roles(id), NOT NULL | |

- `User.roles` is a `List`, so Hibernate maps it as a bag: no primary key or unique key is declared on this table (not verified on a real DB).
- No `ON DELETE CASCADE` in the schema. Delete is soft, so rows stay.

### permission_role (Join Table)

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| permission_id | BIGINT | FK → permissions(id), NOT NULL | |
| role_id | BIGINT | FK → roles(id), NOT NULL | |

- `Role.permissions` is a `List`, so Hibernate maps it as a bag: no primary key or unique key is declared on this table (not verified on a real DB).
- No `ON DELETE CASCADE` in the schema. Delete is soft, so rows stay.

### refresh_tokens

| Column | Type | Constraints | Description |
|--------|------|-------------|-------------|
| id | BIGINT | PK, AUTO_INCREMENT | |
| token | VARCHAR(512) | NOT NULL, UNIQUE | SHA-256 hex digest (64 chars) of the refresh JWT |
| user_id | BIGINT | FK → users(id), NOT NULL | Token owner |
| expires_at | DATETIME(6) | NOT NULL | When this token expires (`Instant`) |
| revoked | BIT / BOOLEAN | NOT NULL | true = invalidated (logout, rotation, user delete). No DB default, Java default is false |
| device_info | VARCHAR(255) | NULLABLE | e.g. "Chrome 120 on Windows 11", "iPhone 15 Pro" |
| ip_address | VARCHAR(45) | NULLABLE | IPv4 or IPv6 (max 45 chars) |
| created_at | DATETIME(6) | NULLABLE | Set by `@PrePersist` in `RefreshToken` (not by auditing) |

Indexes:
- `UNIQUE` on `token` (from `@Column(unique = true)`). The entity declares no other index; MySQL indexes the `user_id` FK automatically.
  There is no index on `expires_at`, so the cleanup `DELETE` scans the table.

Notes:
- `token` column: stores the SHA-256 hash of the JWT (`AuthServiceImpl.hashToken`), never the raw JWT
- `ip_address` VARCHAR(45): supports both IPv4 ("192.168.1.1") and IPv6 ("2001:0db8:85a3:0000:0000:8a2e:0370:7334")
- `device_info`: parsed from `User-Agent` header — best effort, not security-critical
- Cleanup: `ScheduledTasks.cleanupExpiredRefreshTokens` deletes rows where `expires_at < now`, but `@Scheduled` is commented out (see Migration Notes)

---

## Audit Columns

`users`, `companies`, `roles`, `permissions`, `attendances` and `holidays` extend `BaseEntity`
(`com.hrmanagement.entity.BaseEntity`) and share these columns. Older `created_at` / `updated_at`
definitions in the tables above now follow this section.

| Column | Type | Constraints | Filled by |
|--------|------|-------------|-----------|
| created_at | DATETIME(6) | NULLABLE, not updatable | Spring Data auditing on insert |
| updated_at | DATETIME(6) | NULLABLE | Spring Data auditing on insert and every update |
| created_by | BIGINT | NULLABLE, not updatable | Caller's user id on insert |
| updated_by | BIGINT | NULLABLE | Caller's user id on insert and every update |
| deleted_at | DATETIME(6) | NULLABLE | `softDelete()`; NULL = row is live |
| deleted_by | BIGINT | NULLABLE | `softDelete()` with the caller's user id |

- `*_by` holds the id of the logged-in user, read from the JWT `userId` claim
  (`SecurityUtil.getCurrentUserId()`). It is NULL when there is no user: seeder, public register,
  scheduled jobs, and the check-in device (API key).
- `*_by` is NOT a foreign key on purpose: users can be soft or hard deleted without touching old audit data.
  To show a name, join `users` on the id.
- Columns are nullable so `ddl-auto: update` can add them to tables that already have rows.
  Existing rows keep NULL in the new columns.
- `refresh_tokens`, `attendance_daily_summaries` and the join tables (`user_role`, `permission_role`) are NOT audited.
  `refresh_tokens` keeps `created_at` only and stays hard-deleted by the cleanup job.

### Soft delete

- `DELETE` endpoints do not remove the row. They set `deleted_at` / `deleted_by`.
- Each entity has `@SQLRestriction("deleted_at IS NULL")`, so every JPA query, `count()` and
  many-to-many collection hides deleted rows. Native SQL does not.
- `@SQLDelete` is a safety net: a stray `repository.deleteById()` also becomes a soft delete
  (without `deleted_by`, and `NOW(6)` uses the MySQL session time zone).
- Side effects on delete:
  - Company: users keep existing, their `company_id` is set to NULL.
  - User: refresh tokens are revoked, attendance records are soft-deleted.
  - Role / Permission: join table rows stay, but the deleted row is hidden from users / roles.
- **Known limit:** unique keys (`users.email`, `companies.name`, `roles.name`,
  `permissions(api_path, method)`, `attendances` is fixed with a generated column) still count deleted rows.
  Re-using a deleted value fails with 409 (`DataIntegrityViolationException` handler).
  MySQL has no partial unique index; fixing this needs a generated column or a rename on delete.
- Tests must hard-delete test data with `TestDataFactory.deleteAllData()`, because
  `repository.deleteAll()` is now a soft delete.

---

## Relationships Summary

| Relationship | Type | Owner Side | Join Config |
|-------------|------|-----------|-------------|
| User → Company | ManyToOne | User | `@JoinColumn(name = "company_id")` |
| User ↔ Role | ManyToMany | User | `@JoinTable(name = "user_role")` |
| Role ↔ Permission | ManyToMany | Role | `@JoinTable(name = "permission_role")` |
| RefreshToken → User | ManyToOne | RefreshToken | `@JoinColumn(name = "user_id", nullable = false)` (`User.refreshTokens` is the inverse `OneToMany`) |
| Attendance → User | ManyToOne | Attendance | `@JoinColumn(name = "user_id", nullable = false)`, `optional = false` |

### JPA Mapping Notes
- All `@ManyToOne` and `@ManyToMany`: `FetchType.LAZY`
- Relations are one-directional, except `User.refreshTokens` (inverse `OneToMany`, `@JsonIgnore`). `Company`, `Role` and `Permission` have no inverse collection.
- No cascade on any relation
- All "delete" below mean soft delete (see Audit Columns)
- Deleting a User does NOT delete the Company
- Deleting a User revokes all their refresh tokens (`revoked = true`) and soft deletes their attendances. `user_role` rows stay.
- Deleting a Role or Permission keeps the `user_role` / `permission_role` rows. `@SQLRestriction` hides the deleted row from the other side.
- Deleting a Company sets `users.company_id` to NULL (`UserRepository.clearCompany`)
- RefreshToken: never cascade delete from User, revoke instead (audit trail)

---

## JPA Entity Mapping Reference

### User.java
```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "company_id")
private Company company;

@ManyToMany(fetch = FetchType.LAZY)
@JoinTable(
    name = "user_role",
    joinColumns = @JoinColumn(name = "user_id"),
    inverseJoinColumns = @JoinColumn(name = "role_id")
)
private List<Role> roles;

@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
@JsonIgnore
private List<RefreshToken> refreshTokens;
```
`User`, `Company`, `Role`, `Permission` and `Attendance` extend `BaseEntity` and carry `@SQLDelete` + `@SQLRestriction`.

### RefreshToken.java
```java
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 512)
    private String token;           // SHA-256 hash of JWT

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private boolean revoked = false;

    @Column(length = 255)
    private String deviceInfo;      // Parsed from User-Agent

    @Column(length = 45)
    private String ipAddress;       // IPv4 or IPv6

    private Instant createdAt;       // set by @PrePersist onCreate(), no audit annotation

    // No-arg constructor (required by JPA)
    public RefreshToken() {}

    // Getters and Setters ...
}
```

### Attendance.java
```java
@Entity
@Table(name = "attendances", uniqueConstraints = {
    @UniqueConstraint(name = "uk_attendances_user_date", columnNames = { "user_id", "work_date" })
})
@SQLDelete(sql = "UPDATE attendances SET deleted_at = NOW(6) WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
public class Attendance extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    private LocalTime checkInTime;
    private LocalTime checkOutTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttendanceStatusEnum status;
}
```

### Role.java
```java
@ManyToMany(fetch = FetchType.LAZY)
@JoinTable(
    name = "permission_role",
    joinColumns = @JoinColumn(name = "role_id"),
    inverseJoinColumns = @JoinColumn(name = "permission_id")
)
private List<Permission> permissions = new ArrayList<>();
```

`Company` and `Permission` have no relation fields (no inverse side).

---

## Sample Data

Source of truth: `PermissionCatalog` (`config/seed/PermissionCatalog.java`). The seeder
(`app.seed-data=true`) creates them on a fresh DB, and `PermissionSynchronizer` adds missing ones to an existing DB.

### Roles (seeded)
| name | description |
|------|-------------|
| SUPER_ADMIN | Full system access (all permissions) |
| HR | Human resources management |
| MANAGER | Department manager |
| USER | Regular employee |

### Users, companies (seeded on a fresh DB only)
4 users (one per role: SUPER_ADMIN, HR, MANAGER, USER) and 3 companies. The password is the
`DEFAULT_PASSWORD` constant in `DatabaseSeeder` (dev data only, change or disable seeding outside development).

### Permissions
49 entries, one per endpoint (`name`, `api_path`, `method`, `module`). Modules: USER, COMPANY, ROLE,
PERMISSION, FILE, ATTENDANCE, HOLIDAY, STATISTIC, LEAVE_ENTITLEMENT, LEAVE_REQUEST, OVERTIME_REQUEST. Example: `CREATE_USER` = `/api/v1/users` POST, `VIEW_USER` = `/api/v1/users/{id}` GET.
Public endpoints (`/auth/*`, `/dashboard`, check-in / check-out) have no permission row.

### Role → Permission Mapping (`PermissionCatalog.ROLE_GRANTS`)
| Role | Permissions |
|------|-------------|
| SUPER_ADMIN | All permissions |
| HR | CREATE/UPDATE_USER, VIEW_USERS, VIEW_USER, VIEW_COMPANIES, VIEW_COMPANY, UPLOAD_FILE, CREATE/UPDATE/DELETE_ATTENDANCE, VIEW_ATTENDANCES, VIEW_ATTENDANCE, CREATE/UPDATE/DELETE_HOLIDAY, VIEW_HOLIDAYS, VIEW_HOLIDAY, RECOMPUTE_STATISTICS, VIEW_MY_ATTENDANCE_STATISTICS, VIEW_USER_ATTENDANCE_STATISTICS, CREATE_LEAVE_ENTITLEMENT, VIEW_USER_LEAVE_ENTITLEMENTS, VIEW_MY_LEAVE_ENTITLEMENTS, CREATE_LEAVE_REQUEST, VIEW_MY_LEAVE_REQUESTS, VIEW_LEAVE_REQUESTS, CANCEL_LEAVE_REQUEST, APPROVE_LEAVE_REQUEST, REJECT_LEAVE_REQUEST, CREATE_OVERTIME_REQUEST, VIEW_MY_OVERTIME_REQUESTS, VIEW_OVERTIME_REQUESTS, CANCEL_OVERTIME_REQUEST, APPROVE_OVERTIME_REQUEST, REJECT_OVERTIME_REQUEST |
| MANAGER | VIEW_USERS, VIEW_USER, VIEW_COMPANIES, VIEW_COMPANY, VIEW_ROLES, VIEW_ROLE, VIEW_ATTENDANCES, VIEW_ATTENDANCE, VIEW_HOLIDAYS, VIEW_HOLIDAY, VIEW_MY_ATTENDANCE_STATISTICS, VIEW_USER_ATTENDANCE_STATISTICS, VIEW_USER_LEAVE_ENTITLEMENTS, VIEW_MY_LEAVE_ENTITLEMENTS, CREATE_LEAVE_REQUEST, VIEW_MY_LEAVE_REQUESTS, VIEW_LEAVE_REQUESTS, CANCEL_LEAVE_REQUEST, APPROVE_LEAVE_REQUEST, REJECT_LEAVE_REQUEST, CREATE_OVERTIME_REQUEST, VIEW_MY_OVERTIME_REQUESTS, VIEW_OVERTIME_REQUESTS, CANCEL_OVERTIME_REQUEST, APPROVE_OVERTIME_REQUEST, REJECT_OVERTIME_REQUEST |
| USER | VIEW_USER, VIEW_COMPANIES, VIEW_COMPANY, UPLOAD_FILE, VIEW_HOLIDAYS, VIEW_HOLIDAY, VIEW_MY_ATTENDANCE_STATISTICS, VIEW_MY_LEAVE_ENTITLEMENTS, CREATE_LEAVE_REQUEST, VIEW_MY_LEAVE_REQUESTS, CANCEL_LEAVE_REQUEST, CREATE_OVERTIME_REQUEST, VIEW_MY_OVERTIME_REQUESTS, CANCEL_OVERTIME_REQUEST |

---

## Migration Notes

- **Total tables: 13** — users, companies, roles, permissions, user_role, permission_role, refresh_tokens, attendances, holidays, attendance_daily_summaries, leave_entitlements, leave_requests, overtime_requests
- Schema managed by Hibernate `ddl-auto`:
  - `application.example.yml` and `application-test.example.yaml` set `ddl-auto: update`. No dev / prod profile files exist in the repo.
  - For production use `validate` or versioned migrations
- For production: use Flyway or Liquibase for versioned migrations (not yet set up)
- Gender stored as `VARCHAR(255)` (no `length` set) with `@Enumerated(EnumType.STRING)` — never ORDINAL
- `refresh_tokens` cleanup: `ScheduledTasks.cleanupExpiredRefreshTokens` exists and `@EnableScheduling` is on, but `@Scheduled` is commented out, so it does not run. Schedule it to DELETE expired rows daily to prevent table bloat
- Enum columns (`users.gender`, `attendances.status`) use `@Enumerated(STRING)`. Hibernate 6.2+ may create a native MySQL `ENUM` instead of VARCHAR. Not verified on a real DB.