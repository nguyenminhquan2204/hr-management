# Statistic Module

Daily attendance summaries (ADR-005 phase 2) and monthly read endpoints (phase 3). Endpoints:
`POST /api/v1/statistics/attendance/recompute`, `GET /api/v1/statistics/attendance/me`, `GET .../users/{userId}`.
Phases 5 and 6 add leave request and overtime numbers. Units are working HOURS (double).

## What it does
- Table `attendance_daily_summaries`: one row per user per day (see DATABASE.md). Derived data, no audit columns, upsert.
- `DailySummaryCalculator` (pure, no DB): day type + check-in + check-out in, numbers out.
  - Worked = time inside the shift (`work-start` to `work-end`) minus the break. Early check-in / late check-out do not count.
  - Needs both times, else worked = 0 and the day is `incomplete` (only one time, or check-out before check-in).
  - Late = check-in after `work-start-time`. Early leave = check-out before `work-end-time`. Both compare times directly, the
    attendance `status` column is not read (its rule may change, see Deferred Issues).
  - Unpaid leave = standard hours minus worked, on working days. Absent all day = 8 hours (not incomplete).
  - WEEKEND and HOLIDAY: all zero. Paid leave and overtime are always 0 until phases 5 and 6.
- `DailySummaryBatchProcessor`: one transaction per batch of 200 users. A user whose calculation throws is logged (id only)
  and skipped. A database error fails the batch; `DailySummaryServiceImpl` then retries user by user.
- `DailySummaryServiceImpl`:
  - `recompute(userId?, from, to)`: validated (from <= to, `to` before today, at most 366 days, unknown user 404).
  - `computeMissingDays()`: from the day after the newest summary up to today (empty table: today only). If today is already
    done, it runs today again. Idempotent.
  - `recomputeIfPast(userId, date)` (`RecomputeService`): skipped when `date` is today or later.
  - `recomputePast(userId, from, to)` (`RecomputeService`): `to` is cut to yesterday, nothing happens when the range is then empty.
    Called by `leave` after a new ledger line (from 01-01 of the year).
- `SummaryLeaveUsageProvider`: implements `leave.LeaveUsageProvider`, sums `paid_leave_hours` of a calendar year (`sumPaidLeaveHours`).
- `StatisticService` / `StatisticServiceImpl` (read only): one `SUM` / `COUNT` query (`sumByUserAndRange`, result `MonthlyTotals`)
  on the summary table for the month. `month` is `yyyy-MM`, default current month (Clock), bad format 400, unknown user 404.
  `asOfDate` = newest summary day inside that month, null when none. `/me` takes the id from the JWT only.
  Response `AttendanceStatisticsResponse`: `remainingLeaveHours` comes from `LeaveBalanceService` (balance of the YEAR of `month`, phase 4).
  Overtime, paid leave, leave request count are `null` (not 0) until phases 5 and 6.
- `DailySummaryJob`: `@Scheduled(cron = ${app.attendance.summary-cron}, zone = Clock bean zone)`. Catches every error so the
  scheduler thread survives.

## Rules to remember
- No summary row for days before the user's account (`created_at`, converted with the Clock zone) and none for soft-deleted users.
- `recompute` refuses today on purpose: the job owns today, and the "newest summary" marker must stay correct.
- HR create / update / delete of a past attendance calls `RecomputeService.recomputeIfPast` (inside the same transaction).
  Device check-in / check-out only touch today, so they do not recompute.
- Single instance only. With several instances every one runs the job: add a distributed lock (ShedLock) first.

## Dependencies
- Reads `attendance` (repository), `user` (repository), `holiday` (`WorkCalendar.dayTypesBetween`, one query for the range), `leave` (`LeaveBalanceService`).
- `attendance` and `leave` depend back on `RecomputeService` only (an interface).

## RBAC
Module `STATISTIC`: `RECOMPUTE_STATISTICS` (HR, SUPER_ADMIN), `VIEW_MY_ATTENDANCE_STATISTICS` (all roles),
`VIEW_USER_ATTENDANCE_STATISTICS` (MANAGER, HR, SUPER_ADMIN).

## Not built yet
- Recompute when a holiday is added or removed (ADR-005 6.3): not wired yet
- Paid leave and leave request count (phase 5), overtime (phase 6)
- Performance check with 5,000 users: phase 7
