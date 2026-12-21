# Statistic Module

Daily attendance summaries (ADR-005 phase 2) and monthly read endpoints (phase 3). Endpoints:
`POST /api/v1/statistics/attendance/recompute`, `GET /api/v1/statistics/attendance/me`, `GET .../users/{userId}`.
Phase 5 added leave request numbers, phase 6 added overtime. Units are working HOURS (double).

## What it does
- Table `attendance_daily_summaries`: one row per user per day (see DATABASE.md). Derived data, no audit columns, upsert.
- `DailySummaryCalculator` (pure, no DB): day type + check-in + check-out in, numbers out.
  - Worked = time inside the shift (`work-start` to `work-end`) minus the break. Early check-in / late check-out do not count.
  - Needs both times, else worked = 0 and the day is `incomplete` (only one time, or check-out before check-in).
  - Late = check-in after `work-start-time`. Early leave = check-out before `work-end-time`. Both compare times directly, the
    attendance `status` column is not read (its rule may change, see Deferred Issues).
  - Leave (3.5), input `DayLeave` (hours of APPROVED requests that day) and the paid balance left in the year:
    paid = min(requested PAID, balance, never below 0); unpaid = UNPAID requests + PAID above the balance
    + `max(0, standard - worked - all requested leave)` (missing hours no request covers). No request: absent all day = 8 unpaid (not incomplete).
    A PENDING / REJECTED / CANCELLED request is never passed in. Late and early flags ignore leave (counted on their own).
  - WEEKEND and HOLIDAY: all zero, leave is ignored. Overtime is always 0 until phase 6.
- `LeavePlan` (one per user per run, not a bean) and `LeavePlanFactory`: the batch processor asks `LeaveRequestQuery` for the approved requests of the
  whole batch (one query). Only users that have some get a plan. The plan holds, per year, `entitledHours - paid leave of the days BEFORE the first
  recomputed day of that year` (stored rows), then the processor walks the days in date order and calls `consume` after each day: the balance is spent
  oldest day first. Days from the first recomputed day on are NOT read from the table (they may hold old values).
- `DailySummaryBatchProcessor`: one transaction per batch of 200 users. A user whose calculation throws is logged (id only)
  and skipped. A database error fails the batch; `DailySummaryServiceImpl` then retries user by user.
- `DailySummaryServiceImpl`:
  - `recompute(userId?, from, to)`: validated (from <= to, `to` before today, at most 366 days, unknown user 404).
  - `computeMissingDays()`: from the day after the newest summary up to today (empty table: today only). If today is already
    done, it runs today again. Idempotent.
  - `recomputeIfPast(userId, date)` (`RecomputeService`): skipped when `date` is today or later.
  - `recomputePast(userId, from, to)` (`RecomputeService`): `to` is cut to yesterday, nothing happens when the range is then empty.
    Called by `leave` after a new ledger line (from 01-01 of the year) and after a request is approved or an approved one is cancelled (from the first day of the request to 31-12).
- Overtime (phase 6): the batch processor reads APPROVED overtime of the whole batch in one query (`OvertimeRequestQuery.approvedHoursByDay`,
  hours per user and day, several requests of one day add up). `DailySummaryCalculator.calculate(..., overtimeHours)` adds it on ANY day type
  (weekend and holiday keep it, every other number stays 0) and never lets it cover a missing hour of the same day (rule 3.4).
  `overtime` calls `RecomputeService.recomputeIfPast(userId, workDate)` when a request is approved or an approved one is cancelled.
- `SummaryLeaveUsageProvider`: implements `leave.LeaveUsageProvider`, sums `paid_leave_hours` of a calendar year (`sumPaidLeaveHours`).
- `StatisticService` / `StatisticServiceImpl` (read only): one `SUM` / `COUNT` query (`sumByUserAndRange`, result `MonthlyTotals`)
  on the summary table for the month. `month` is `yyyy-MM`, default current month (Clock), bad format 400, unknown user 404.
  `asOfDate` = newest summary day inside that month, null when none. `/me` takes the id from the JWT only.
  Response `AttendanceStatisticsResponse`: `remainingLeaveHours` comes from `LeaveBalanceService` (balance of the YEAR of `month`, phase 4).
  `paidLeaveHours` = SUM of the month. `leaveRequestCount` = APPROVED requests CREATED in the month (`created_at`, Clock zone), from `LeaveRequestQuery`.
  `overtimeHours` = SUM of `overtime_hours` of the month (0 when there is none).
- `DailySummaryJob`: `@Scheduled(cron = ${app.attendance.summary-cron}, zone = Clock bean zone)`. Catches every error so the
  scheduler thread survives.

## Rules to remember
- No summary row for days before the user's account (`created_at`, converted with the Clock zone) and none for soft-deleted users.
- `recompute` refuses today on purpose: the job owns today, and the "newest summary" marker must stay correct.
- HR create / update / delete of a past attendance calls `RecomputeService.recomputeIfPast` (inside the same transaction).
  Device check-in / check-out only touch today, so they do not recompute.
- Single instance only. With several instances every one runs the job: add a distributed lock (ShedLock) first.

## Dependencies
- Reads `attendance` (repository), `user` (repository), `holiday` (`WorkCalendar.dayTypesBetween`, one query for the range), `leave` (`LeaveBalanceService`, `LeaveRequestQuery`), `overtime` (`OvertimeRequestQuery`).
- `attendance`, `leave` and `overtime` depend back on `RecomputeService` only (an interface).

## RBAC
Module `STATISTIC`: `RECOMPUTE_STATISTICS` (HR, SUPER_ADMIN), `VIEW_MY_ATTENDANCE_STATISTICS` (all roles),
`VIEW_USER_ATTENDANCE_STATISTICS` (MANAGER, HR, SUPER_ADMIN).

## Not built yet
- Recompute when a holiday is added or removed (ADR-005 6.3): not wired yet
- Performance check with 5,000 users: phase 7

- **Messages (ADR-006)**: errors use `LocalizedMessage` keys, success and validation texts are keys too. Add new texts to `messages.properties` and `messages_vi.properties` (PROJECT-RULES section 19).
