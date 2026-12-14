# Leave Module

Annual leave ledger and balance (ADR-005 phase 4). Endpoints: `/api/v1/leave-entitlements`. Units are working HOURS (double).
Leave requests come in phase 5.

## Rules
- Table `leave_entitlements`: one line per grant or adjustment. **Append only**: no update or delete API (see DATABASE.md).
  Column is `leave_year` (not `year`, a SQL function name).
- `GRANT`: hours greater than 0. `ADJUST`: hours not 0 (can be negative) and a **note is required**. Both checked in the service (400).
  `year` is 2000 to 2100, `hours` is -1000 to 1000 (bean validation).
- Balance of a year (`LeaveBalance.calculate`, pure, no DB):
  `granted + adjusted - used`. `granted` = sum of GRANT lines, or `app.leave.annual-hours` when the year has **no** GRANT line
  (a GRANT replaces the default, it is not added to it). Several GRANT lines add up. Results are rounded to 4 decimals.
- Not carried over: each year is read from its own lines only. Leave left in 2026 does not reach 2027.
- The balance can be negative when an ADJUST is too large. The API returns it as is.
- `used` = sum of `paid_leave_hours` of the year in the daily summaries. Always 0 until phase 5.
- After `POST`, `RecomputeService.recomputePast(userId, 01-01, 12-31 of that year)` runs in the same transaction
  (today and later are cut, the end-of-day job handles them). Until phase 5 it changes no number, but it is already wired (ADR-005 6.3).
- `GET .../me` takes the id from the JWT only. `GET .../users/{userId}`: 404 when the user does not exist.
- `year` query is optional (default: current year of the `Clock` bean), outside 2000 to 2100 gives 400.

## Dependencies
- `user` (repository: existence check, ManyToOne).
- `statistic`: only the `RecomputeService` interface. `leave` does not read the statistic repository: "used leave" comes through
  `LeaveUsageProvider` (owned here, implemented by `statistic.summary.SummaryLeaveUsageProvider`).
- `statistic` calls `LeaveBalanceService` to fill `remainingLeaveHours`.

## RBAC
Module `LEAVE_ENTITLEMENT`: `CREATE_LEAVE_ENTITLEMENT` (HR, SUPER_ADMIN), `VIEW_USER_LEAVE_ENTITLEMENTS` (HR, MANAGER, SUPER_ADMIN),
`VIEW_MY_LEAVE_ENTITLEMENTS` (all roles). MANAGER can read any user's ledger (no department filter yet).

## Not built yet
- Leave requests and the real `used` number (phase 5)
- Reversing a wrong line: add an opposite ADJUST (there is no delete)
