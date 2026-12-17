# Holiday Module

Public holidays and the work calendar (ADR-005 phase 1). Endpoints: `/api/v1/holidays`.

## Rules
- A holiday is one whole day (`holiday_date`) with a `name`. No half days.
- One active holiday per date. `HolidayServiceImpl` checks it (409). There is no DB unique constraint
  (it would count soft-deleted rows); the optional MySQL functional index is in DATABASE.md.
- `year` filter on the list: from 01-01 to 12-31 of that year. Default sort is `holidayDate,asc`.
- Delete is a soft delete.

## WorkCalendar (used by the statistic module in later phases)
- `isWorkingDay(date)`: the weekday is in `app.attendance.working-days` AND the date is not a holiday.
- `isHoliday(date)`: true even on a weekend.
- `workingDaysBetween(from, to)`: both ends included, oldest first, one DB query for the whole range.
  Throws `InvalidRequestException` when `from` is after `to`.
- `dayTypesBetween(from, to)`: day type of every day (WORKDAY / WEEKEND / HOLIDAY, holiday wins), one query. Used by the daily summary job.
- `standardHours()`: from `AttendanceProperties.standardHours()` (default 8.0).
- Times use `LocalDate` (no time zone), like the attendance module.

## Dependencies
- None on other features. `AttendanceProperties` (config) holds the working days and shift.

## RBAC
Module `HOLIDAY` in `config/seed/PermissionCatalog`. SUPER_ADMIN and HR: full CRUD. MANAGER and USER: view only.

## Not built yet
- Half-day holidays
- Bulk import of a year of holidays
- Recompute of daily summaries when a holiday is added or removed (ADR-005 6.3, not wired yet)

- **Messages (ADR-006)**: errors use `LocalizedMessage` keys, success and validation texts are keys too. Add new texts to `messages.properties` and `messages_vi.properties` (PROJECT-RULES section 19).
