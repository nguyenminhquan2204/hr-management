# Overtime Module

Overtime requests (ADR-005 phase 6). Endpoints: `/api/v1/overtime-requests`. Units are working HOURS (double).
Same shape as leave requests (phase 5), but simpler: one day, one time range, no balance.

## Rules
- Table `overtime_requests` (`OvertimeRequest`, extends `BaseEntity`). Only `status` changes after creation. Hours are NOT stored:
  `OvertimeRequest.hours()` = `endTime - startTime`.
- `OvertimeRequestValidator` (create, all failures 400 except overlap 409):
  - `endTime` after `startTime` (same day, so no overnight overtime).
  - Both times a multiple of `app.leave.hour-step` (0.5 hour, counted from midnight), same helper rule as leave.
  - Working day (`WorkCalendar.isWorkingDay`): `startTime` not before `app.attendance.work-end-time`. Weekend and holiday: any time.
  - No overlap with a PENDING or APPROVED request of the same user on the same day (409). Touching ends are fine.
  - Past days are allowed (answer N6).
- Status flow: `PENDING` to `APPROVED` / `REJECTED` (decider), `PENDING` or `APPROVED` to `CANCELLED` (owner, or someone allowed to decide).
  Anything else is 409.
- `OvertimeApprovalPolicy`: same rule as leave (employee request by HR / MANAGER / SUPER_ADMIN; HR / MANAGER / SUPER_ADMIN request by SUPER_ADMIN only).
  Deciding your own request is 400 (this check is ACTIVE here, unlike `LeaveApprovalPolicy` where it is commented out, see PROJECT-STATUS).
  Roles come from the DB, not the JWT. Open question N8: with one SUPER_ADMIN only, their own request can never be decided.
- Approve and cancel-of-APPROVED call `RecomputeService.recomputeIfPast(userId, workDate)`. Overtime does not touch the leave balance, so only that
  day changes. Today and later are left to the end-of-day job. Reject and cancel of a PENDING request change no number.
- `OvertimeRequestQuery` (owned here, `OvertimeRequestQueryImpl`): read-only door for `statistic`, APPROVED hours grouped by user and day in one query.
  `statistic` never sees the entity or the repository.
- List filter: `OvertimeRequestSpecification` (status, userId, month by `workDate`). `/me` is always limited to the caller.

## Dependencies
- `user` (repository: existence check, ManyToOne, roles for the approval rule), `holiday` (`WorkCalendar`), config `AttendanceProperties`, `LeaveProperties` (hour step).
- `statistic`: only the `RecomputeService` interface. `statistic` calls `OvertimeRequestQuery`.

## RBAC
Module `OVERTIME_REQUEST`: `CREATE_OVERTIME_REQUEST`, `VIEW_MY_OVERTIME_REQUESTS`, `CANCEL_OVERTIME_REQUEST` (all roles);
`VIEW_OVERTIME_REQUESTS`, `APPROVE_OVERTIME_REQUEST`, `REJECT_OVERTIME_REQUEST` (HR, MANAGER, SUPER_ADMIN). MANAGER sees every request (no department filter yet).

## Not built yet
- Editing a request (cancel it and create a new one)
- Overtime that goes past midnight (one request is one day)
- Recompute when a holiday is added or removed changes whether a day needs `startTime >= work-end-time` (old requests keep their numbers)

- **Messages (ADR-006)**: errors use `LocalizedMessage` keys, success and validation texts are keys too. Add new texts to `messages.properties` and `messages_vi.properties` (PROJECT-RULES section 19).
