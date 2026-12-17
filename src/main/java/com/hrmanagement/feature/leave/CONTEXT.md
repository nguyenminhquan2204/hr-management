# Leave Module

Annual leave ledger and balance (phase 4) and leave requests (phase 5). Endpoints: `/api/v1/leave-entitlements`, `/api/v1/leave-requests`.
Units are working HOURS (double).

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
- `used` = sum of `paid_leave_hours` of the year in the daily summaries (filled from approved PAID requests).
- After `POST`, `RecomputeService.recomputePast(userId, 01-01, 12-31 of that year)` runs in the same transaction
  (today and later are cut, the end-of-day job handles them). It re-spends the balance of that year (ADR-005 6.3).
- `GET .../me` takes the id from the JWT only. `GET .../users/{userId}`: 404 when the user does not exist.
- `year` query is optional (default: current year of the `Clock` bean), outside 2000 to 2100 gives 400.

## Leave requests (phase 5)
- Table `leave_requests` (`LeaveRequest`, extends `BaseEntity`). Only `status` changes after creation. Types: `PAID` / `UNPAID`; duration:
  `FULL_DAY`, `HALF_DAY` (one day + MORNING / AFTERNOON), `RANGE` (from date+time to date+time). Hours are NOT stored.
- `LeaveSpan` (record): the part of a request that decides the hours. `LeaveHoursCalculator` (pure): `hoursOn(span, day)`, `totalHours(span, dayTypes)`,
  `slotOn(span, day)`. FULL_DAY = standard hours per working day, HALF_DAY = half of it, RANGE = overlap with the shift minus the break
  (15/12 14:00 to 17/12 11:00 = 4 + 8 + 2 = 14). Weekend and holiday cost 0.
- `LeaveRequestValidator` (create): `toDate` defaults to `fromDate`, at most 366 days, HALF_DAY needs a session and one day, RANGE needs times inside the
  shift and a multiple of `app.leave.hour-step` (counted from midnight), same-day `toTime` after `fromTime`, at least some working hours (else 400),
  no overlap with a PENDING / APPROVED request of the same user (409, compared per working day on time slots, so morning + afternoon is fine).
  Fields that do not belong to the duration type are dropped. Past dates are allowed.
- Status flow: `PENDING` to `APPROVED` / `REJECTED` (decider), `PENDING` or `APPROVED` to `CANCELLED` (owner, or someone allowed to decide).
  Anything else is 409. Reject and cancel of a PENDING request change no number.
- `LeaveApprovalPolicy`: employee request by HR / MANAGER / SUPER_ADMIN; request of an HR / MANAGER / SUPER_ADMIN by SUPER_ADMIN only;
  deciding your own request is 400, wrong role is 403 (`LocalizedAccessDeniedException`, translated in `GlobalExceptionHandler`). Roles are read from the DB, not the JWT.
  Open question N8 of the ADR: with one SUPER_ADMIN only, their own request can never be decided.
- Approve and cancel-of-APPROVED call `RecomputeService.recomputePast(userId, fromDate, 31/12 of the year of toDate)`. The whole rest of the year is
  recomputed because paid leave is spent in date order: a new earlier request can take the balance of a later one. The balance does not carry over,
  so the year end is enough. Today and later are left to the end-of-day job.
- `LeaveRequestQuery` (owned here, `LeaveRequestQueryImpl`): read-only door for `statistic` (approved spans of many users in one query, and the count of
  APPROVED requests created in a time range). `statistic` never sees the entity or the repository.
- List filter: `LeaveRequestSpecification` (status, userId, month = requests touching the month). `/me` is always limited to the caller.

## Dependencies
- `user` (repository: existence check, ManyToOne, roles for the approval rule), `holiday` (`WorkCalendar` for day types), config `AttendanceProperties`, `LeaveProperties`.
- `statistic`: only the `RecomputeService` interface. `leave` does not read the statistic repository: "used leave" comes through
  `LeaveUsageProvider` (owned here, implemented by `statistic.summary.SummaryLeaveUsageProvider`).
- `statistic` calls `LeaveBalanceService` (`getBalance`, and `entitledHours` for the day-by-day spending) and `LeaveRequestQuery`.

## RBAC
Module `LEAVE_ENTITLEMENT`: `CREATE_LEAVE_ENTITLEMENT` (HR, SUPER_ADMIN), `VIEW_USER_LEAVE_ENTITLEMENTS` (HR, MANAGER, SUPER_ADMIN),
`VIEW_MY_LEAVE_ENTITLEMENTS` (all roles). MANAGER can read any user's ledger (no department filter yet).
Module `LEAVE_REQUEST`: `CREATE_LEAVE_REQUEST`, `VIEW_MY_LEAVE_REQUESTS`, `CANCEL_LEAVE_REQUEST` (all roles); `VIEW_LEAVE_REQUESTS`,
`APPROVE_LEAVE_REQUEST`, `REJECT_LEAVE_REQUEST` (HR, MANAGER, SUPER_ADMIN). MANAGER sees every request (no department filter yet).

## Not built yet
- The response has no total hours per request (they depend on the calendar, see the statistics instead)
- Editing a request (cancel it and create a new one)
- Reversing a wrong line: add an opposite ADJUST (there is no delete)

- **Messages (ADR-006)**: errors use `LocalizedMessage` keys, success and validation texts are keys too. Add new texts to `messages.properties` and `messages_vi.properties` (PROJECT-RULES section 19).
