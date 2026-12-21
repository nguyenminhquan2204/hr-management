# ADR-005: Kế hoạch triển khai theo phase

> Trạng thái: **DRAFT, chờ duyệt** | Đi kèm [005-attendance-statistics-design.md](005-attendance-statistics-design.md) (quy tắc tính, schema, API).
> **Đơn vị: giờ làm việc (số thực), không dùng phút.** Chỗ nào ghi "phút" bên dưới đọc là giờ khi code.
> Quy ước: mỗi phase là một nhánh và một PR riêng, có test và tài liệu đi kèm. Chưa code phase nào.

---

## Tổng quan

| Phase | Tên | Schema | Chỉ số có thêm | Phụ thuộc |
|---|---|---|---|---|
| 0 | Cấu hình nền | Không | Không | Không |
| 1 | Ngày lễ và lịch làm việc | 1 bảng | Không | Phase 0 |
| 2 | Tổng hợp ngày và cronjob (chỉ chấm công) | 1 bảng | 1, 7, 8 và phần thiếu giờ của 4 | Phase 0, 1 |
| 3 | Endpoint thống kê | Không | Xem được qua API | Phase 2 |
| 4 | Phép năm (sổ cái) | 1 bảng | 5 | Phase 3 |
| 5 | Đơn nghỉ phép | 1 bảng | 3, 4 (đầy đủ), 6 | Phase 1, 2, 4 |
| 6 | Đơn OT | 1 bảng | 2 | Phase 2, 3 |
| 7 | Hoàn thiện | Không | Không | Tất cả |

Phase 4 và Phase 6 độc lập với nhau, có thể đổi thứ tự. Phase 5 phải sau Phase 4.

Quy tắc chung cho **mọi phase**:
- Theo `docs/PROJECT-RULES.md`: constructor injection, service interface + impl, DTO là record, `@Valid`, `ApiResponse`, file dưới 300 dòng, method dưới 50 dòng.
- Entity mới (trừ bảng tổng hợp) `extends BaseEntity` (audit, xóa mềm).
- Permission mới thêm vào `PermissionCatalog` và `ROLE_GRANTS`. Nhớ `app.seed-data=true` để `PermissionSynchronizer` thêm vào DB đang chạy.
- Test: unit cho logic, integration (MySQL, `@ActiveProfiles("test")`) cho API. Mỗi API có happy path, validation, not found, 401, 403.
- Cuối phase: cập nhật `API_SPEC.md`, `DATABASE.md`, `ARCHITECTURE.md`, `CONTEXT.md` của feature, `PROJECT-STATUS.md`.

---

## Phase 0: Cấu hình nền

**Mục tiêu:** có đủ cấu hình ca làm, nghỉ trưa, ngày làm việc, giờ chạy cron, phép năm. App từ chối cấu hình sai.

**Việc cần làm**
- [x] Mở rộng `AttendanceProperties` (`config/`): `workEndTime`, `breakStartTime`, `breakEndTime`, `workingDays` (`Set<DayOfWeek>`), `summaryCron`.
- [x] Tạo `LeaveProperties` (`app.leave.*`): `annualHours`, `hourStep`.
- [x] Hàm kiểm tra khi khởi động: `work-start < break-start < break-end < work-end`, `workingDays` không rỗng, `hourStep > 0`. Sai thì ném lỗi, app không chạy.
- [x] Thêm hàm tiện ích tính `standardHours()` (mặc định 8).
- [x] Cập nhật `application.example.yml` với các biến môi trường (xem mục 2 của file thiết kế).

**Schema / API / Permission:** không có.

**Test:** unit cho kiểm tra cấu hình (mặc định đúng, thứ tự giờ sai, ngày làm việc rỗng, `standardHours`).

**Xong khi:** app khởi động với cấu hình mặc định, và dừng với thông báo rõ khi cấu hình sai.

---

## Phase 1: Ngày lễ và lịch làm việc

**Mục tiêu:** hệ thống biết một ngày có phải ngày làm việc hay không.

**Việc cần làm**
- [x] Package `feature/holiday/`: entity `Holiday` (`holiday_date`, `name`), repository, service, controller, DTO record.
- [x] Unique `holiday_date` cho bản ghi chưa xóa (cùng cách xử lý như `attendances`: index hàm của MySQL, ghi SQL vào `DATABASE.md`).
- [x] CRUD `/api/v1/holidays`, danh sách có phân trang và lọc theo năm.
- [x] `WorkCalendar` (interface + impl): `isWorkingDay(date)`, `workingDaysBetween(from, to)`, `standardHours()`.
- [x] Permission module `HOLIDAY`: ghi cho SUPER_ADMIN, HR; xem cho mọi role.

**API**

| Method | Path | Quyền |
|---|---|---|
| GET | `/api/v1/holidays?year=` | mọi role |
| GET | `/api/v1/holidays/{id}` | mọi role |
| POST | `/api/v1/holidays` | HR, SUPER_ADMIN |
| PUT | `/api/v1/holidays` | HR, SUPER_ADMIN |
| DELETE | `/api/v1/holidays/{id}` | HR, SUPER_ADMIN |

**Test:** unit `WorkCalendar` (thứ 7, chủ nhật, ngày lễ giữa tuần, khoảng ngày qua tháng); CRUD; trùng ngày trả 409; 401/403.

**Xong khi:** `WorkCalendar` trả đúng cho cuối tuần và ngày lễ.

---

## Phase 2: Tổng hợp ngày và cronjob (chỉ chấm công)

**Mục tiêu:** cuối mỗi ngày, hệ thống tính và ghi số liệu chấm công từng người vào DB.

**Việc cần làm**
- [x] Package `feature/statistic/`: entity `AttendanceDailySummary` (không `BaseEntity`, xem mục 5.5 file thiết kế), unique `(user_id, work_date)`.
- [x] `DailySummaryCalculator` (hàm thuần): nhận check-in/out, loại ngày, config, trả `worked`, `late`, `early`, `incomplete`, `unpaid` (phase này `unpaid = S trừ worked` trên ngày làm việc).
- [x] `DailySummaryService.recompute(userId, from, to)` và `computeMissingDays()` (cùng `DailySummaryBatchProcessor` xử lý từng lô): lấy attendance, hỏi `WorkCalendar`, gọi calculator, upsert.
- [x] `DailySummaryJob`: `@Scheduled(cron = "${app.attendance.summary-cron}")`. Lặp user chưa xóa theo lô, một user lỗi thì log và bỏ qua, bù ngày bị lỡ, idempotent. Chỉ tạo bản ghi từ ngày tạo tài khoản.
- [x] `POST /api/v1/statistics/attendance/recompute` (body: `userId` tùy chọn, `from`, `to`). Giới hạn tối đa 366 ngày mỗi lần gọi, `to` phải trước hôm nay (hôm nay do cron lo). Đã code.
- [x] Khi HR tạo, sửa, xóa attendance của ngày đã qua: gọi tính lại ngày đó (qua interface `RecomputeService`, không để `attendance` phụ thuộc repository của `statistic`).
- [x] Permission module `STATISTIC`: `RECOMPUTE_STATISTICS` cho HR, SUPER_ADMIN.

**Schema:** `attendance_daily_summaries` (mục 5.5).

**Test**
- Unit calculator: 08:50-18:10 ra 480; 09:20-18:00 ra 460 và đi muộn; về sớm; đúng biên 09:00 và 18:00; check-in/out trước, trong, sau nghỉ trưa; thiếu check-out; không có bản ghi; cuối tuần; ngày lễ.
- Integration cron với `Clock` cố định: chạy hai lần cho cùng kết quả; bù ngày lỡ; user mới tạo; user đã xóa bị bỏ qua.
- Recompute: 403 cho USER, 400 khi khoảng quá 366 ngày.

**Xong khi:** sau khi cron chạy, bảng có đúng số liệu chỉ số 1, 7, 8 và phần thiếu giờ của chỉ số 4.

---

## Phase 3: Endpoint thống kê

**Mục tiêu:** xem được thống kê qua API.

**Việc cần làm**
- [x] `StatisticController`, `StatisticService` (interface + impl), `AttendanceStatisticsResponse` (record).
- [x] Tổng hợp tháng bằng một truy vấn `SUM` / `COUNT` trên `attendance_daily_summaries`. `asOfDate` là `max(work_date)` của người đó trong bảng.
- [x] Trường chưa có dữ liệu (OT, nghỉ có lương, phép còn lại, số đơn) trả `null`.
- [x] Tham số `month` (`yyyy-MM`, mặc định tháng hiện tại), sai định dạng trả 400.
- [x] Permission `VIEW_MY_ATTENDANCE_STATISTICS` (mọi role), `VIEW_USER_ATTENDANCE_STATISTICS` (MANAGER, HR, SUPER_ADMIN).

**API**

| Method | Path | Quyền |
|---|---|---|
| GET | `/api/v1/statistics/attendance/me?month=` | mọi role |
| GET | `/api/v1/statistics/attendance/users/{userId}?month=` | MANAGER, HR, SUPER_ADMIN |

**Test:** happy path, tháng không có dữ liệu (số 0, `asOfDate` null), `month` sai 400, `userId` không có 404, không token 401, USER gọi `/users/{id}` 403, `/me` chỉ trả dữ liệu của chính người gọi.

**Xong khi:** xem được 3 chỉ số đầu qua API.

---

## Phase 4: Phép năm (sổ cái)

**Mục tiêu:** biết mỗi người còn bao nhiêu phút phép trong năm.

**Việc cần làm**
- [x] Package `feature/leave/`: entity `LeaveEntitlement` (`user_id`, `year`, `kind` = `GRANT` / `ADJUST`, `minutes`, `note`). Chỉ thêm dòng, không có API sửa.
- [x] `LeaveBalanceService`: `granted` (dòng `GRANT`, mặc định `annualMinutes` nếu năm đó chưa có), `adjusted`, `used` (tổng `paid_leave_minutes` trong năm từ bảng tổng hợp), `remaining`. Không chuyển phép sang năm sau.
- [x] API cấp và điều chỉnh phép, xem sổ cái của một người. `ADJUST` bắt buộc có `note`.
- [x] Khi thêm `GRANT` / `ADJUST`: tính lại từ 01/01 của năm đó tới hôm qua (qua `RecomputeService`). Phase này `used = 0` nên chưa đổi gì, nhưng móc nối sẵn.
- [x] Thêm `remainingLeaveMinutes` vào thống kê.
- [x] Permission module `LEAVE_ENTITLEMENT` cho HR, SUPER_ADMIN; xem sổ cái của chính mình cho mọi role.

**API**

| Method | Path | Quyền |
|---|---|---|
| POST | `/api/v1/leave-entitlements` | HR, SUPER_ADMIN |
| GET | `/api/v1/leave-entitlements/users/{userId}?year=` | HR, MANAGER, SUPER_ADMIN |
| GET | `/api/v1/leave-entitlements/me?year=` | mọi role |

**Test:** unit số dư (có và không có `GRANT`, `ADJUST` âm, hai năm khác nhau không cộng dồn); API (thiếu `note` 400, 403).

**Xong khi:** `remainingLeaveMinutes` đúng.

> Đã code (2026-12-14), đơn vị giờ: `leave_year` thay cho `year` (tránh tên hàm SQL), `used` đọc qua `LeaveUsageProvider` (leave sở hữu, statistic cài đặt) để `leave` không đụng repository của `statistic`. Quyền: `CREATE_LEAVE_ENTITLEMENT`, `VIEW_USER_LEAVE_ENTITLEMENTS` (HR, MANAGER, SUPER_ADMIN), `VIEW_MY_LEAVE_ENTITLEMENTS` (mọi role).


---

## Phase 5: Đơn nghỉ phép

**Mục tiêu:** tạo, duyệt đơn nghỉ và tính đúng nghỉ có lương, không lương, số đơn.

**Việc cần làm**
- [x] Entity `LeaveRequest` (mục 5.2 file thiết kế): `type` (`PAID` / `UNPAID`), `duration_type` (`FULL_DAY`, `HALF_DAY`, `RANGE`), ngày và giờ, `status`, người duyệt.
- [x] `LeaveMinutesCalculator` (hàm thuần): đổi đơn thành phút từng ngày; bỏ cuối tuần và ngày lễ; `RANGE` tính theo ngày đầu, ngày giữa, ngày cuối.
- [x] Kiểm tra khi tạo: `to_date >= from_date`, giờ nằm trong ca, bội số của `minuteStep`, `HALF_DAY` chỉ một ngày, không chồng đơn `PENDING` / `APPROVED` của cùng người. Cho phép ngày đã qua.
- [x] Luồng trạng thái: `PENDING` thành `APPROVED` / `REJECTED` (người duyệt) hoặc `CANCELLED` (người tạo, hoặc người duyệt). Đơn đã duyệt mà hủy thì tính lại.
- [x] Quy tắc người duyệt (service): đơn nhân viên do HR, MANAGER, SUPER_ADMIN duyệt; đơn của HR, MANAGER do SUPER_ADMIN duyệt; không tự duyệt.
- [x] Mở rộng `DailySummaryCalculator` theo bảng 3.5: trừ phép trước theo thứ tự ngày, hết phép thì phần vượt thành không lương, đơn chưa duyệt coi như không có.
- [x] Móc tính lại (6.3): duyệt, từ chối, hủy đơn có ngày đã qua thì tính lại từ ngày sớm nhất của đơn tới hôm qua.
- [x] Thêm `paidLeaveMinutes`, `unpaidLeaveMinutes` đầy đủ, `leaveRequestCount` (chỉ `APPROVED`, theo `created_at` trong tháng) vào thống kê.
- [x] Permission module `LEAVE_REQUEST`: tạo, xem của mình, hủy (mọi role); xem tất cả, duyệt, từ chối (HR, MANAGER, SUPER_ADMIN).

**API**

| Method | Path | Quyền |
|---|---|---|
| POST | `/api/v1/leave-requests` | mọi role |
| GET | `/api/v1/leave-requests/me` | mọi role |
| GET | `/api/v1/leave-requests` (có lọc trạng thái, người, tháng) | HR, MANAGER, SUPER_ADMIN |
| PUT | `/api/v1/leave-requests/{id}/cancel` | mọi role (service kiểm tra chủ đơn) |
| PUT | `/api/v1/leave-requests/{id}/approve` | HR, MANAGER, SUPER_ADMIN |
| PUT | `/api/v1/leave-requests/{id}/reject` | HR, MANAGER, SUPER_ADMIN |

**Test**
- Unit `LeaveMinutesCalculator`: ví dụ 15/12 14:00 đến 17/12 11:00 ra 840; qua cuối tuần; qua ngày lễ; nửa ngày; một ngày; đơn vắt qua tháng.
- Unit calculator tổng hợp: hết phép giữa đơn, thứ tự trừ phép, `UNPAID`, đơn `PENDING`, đi muộn có và không có đơn.
- Integration: luồng tạo, duyệt, tính lại; duyệt đơn quá khứ làm đổi số liệu cũ; 400 khi tự duyệt; 403 khi USER duyệt; 409 khi chồng đơn; đơn của HR do HR duyệt thì bị từ chối.

**Xong khi:** chỉ số 3, 4, 6 đúng; chỉ số 5 trừ đúng phép đã dùng.

---

> Đã code (2026-12-14), đơn vị giờ: `LeaveMinutesCalculator` thành `LeaveHoursCalculator`, `minuteStep` thành `app.leave.hour-step`. Khác với kế hoạch:
> - Tính lại khi duyệt, hoặc hủy đơn đã duyệt: từ ngày đầu của đơn tới **31/12 của năm ngày cuối** (cắt ở hôm qua), vì phép không chuyển năm. Từ chối và hủy đơn `PENDING` không đổi số nên không tính lại.
> - Cron và recompute dùng `LeavePlan`: số dư đầu năm trừ phép đã dùng **trước** ngày đầu của đợt tính, rồi trừ dần theo thứ tự ngày.
> - `statistic` đọc đơn qua `LeaveRequestQuery` (leave sở hữu), không đụng repository của `leave`.
> - Quyền duyệt kiểm tra trong `LeaveApprovalPolicy` (đọc role từ DB). Tự duyệt 400, thiếu quyền 403, sai trạng thái và chồng đơn 409.
> - Response đơn không có tổng giờ (phụ thuộc lịch). `overtimeHours` vẫn `null` tới phase 6.
> - Quyền: `CREATE_LEAVE_REQUEST`, `VIEW_MY_LEAVE_REQUESTS`, `CANCEL_LEAVE_REQUEST` (mọi role); `VIEW_LEAVE_REQUESTS`, `APPROVE_LEAVE_REQUEST`, `REJECT_LEAVE_REQUEST` (HR, MANAGER, SUPER_ADMIN).

---

## Phase 6: Đơn OT

**Mục tiêu:** tạo, duyệt đơn OT và cộng vào thống kê.

**Việc cần làm**
- [x] Package `feature/overtime/`: entity `OvertimeRequest` (mục 5.4), service, controller.
- [x] Kiểm tra khi tạo: `end_time > start_time`, cùng ngày, bội số của `minuteStep`, không chồng đơn OT của cùng người; ngày làm việc thì `start_time >= work-end-time`; cuối tuần và ngày lễ thì khung giờ bất kỳ.
- [x] Luồng trạng thái và quy tắc người duyệt giống Phase 5.
- [x] `DailySummaryCalculator` cộng `overtime_minutes` từ đơn `APPROVED` của ngày đó. Duyệt hoặc hủy đơn của ngày đã qua thì tính lại ngày đó.
- [x] Thêm `overtimeMinutes` vào thống kê.
- [x] Permission module `OVERTIME_REQUEST`, cùng phân quyền với đơn nghỉ.

**API:** giống `/api/v1/leave-requests`, đổi path thành `/api/v1/overtime-requests`.

**Test:** unit validation (trước giờ kết thúc ca bị từ chối, cuối tuần cho phép, chồng đơn); cộng OT chỉ từ đơn đã duyệt; integration luồng duyệt và tính lại.

**Xong khi:** đủ 8 chỉ số.

> Đã code (2026-12-17), đơn vị giờ. Khác với kế hoạch:
> - Package `feature/overtime/` phẳng (không chia sub-package). Giờ OT không lưu, tính từ `end_time - start_time` (`OvertimeRequest.hours()`).
> - Tính lại khi duyệt, hoặc hủy đơn đã duyệt: chỉ ngày của đơn, qua `RecomputeService.recomputeIfPast`. OT không đụng số dư phép nên không cần tính cả năm.
> - `statistic` đọc OT qua `OvertimeRequestQuery` (overtime sở hữu): giờ đã duyệt theo từng người và từng ngày, một truy vấn cho cả lô.
> - `DailySummaryCalculator` cộng OT cho **mọi loại ngày** (cuối tuần, ngày lễ giữ OT, các số khác vẫn 0). OT không bù phần thiếu giờ của ngày đó.
> - `OvertimeApprovalPolicy` riêng, cùng quy tắc với leave. Tự duyệt đơn của mình trả 400 (kiểm tra này **bật**, khác `LeaveApprovalPolicy` đang comment).
> - `overtimeHours` trong thống kê hết `null`: trả tổng giờ OT đã duyệt của tháng (0 khi không có).
> - Quyền: `CREATE_OVERTIME_REQUEST`, `VIEW_MY_OVERTIME_REQUESTS`, `CANCEL_OVERTIME_REQUEST` (mọi role); `VIEW_OVERTIME_REQUESTS`, `APPROVE_OVERTIME_REQUEST`, `REJECT_OVERTIME_REQUEST` (HR, MANAGER, SUPER_ADMIN).

---

## Phase 7: Hoàn thiện

**Việc cần làm**
- [ ] Chạy toàn bộ test với MySQL, sửa lỗi. Ghi lại kết quả vào `PROJECT-STATUS.md`.
- [ ] Rà soát phụ thuộc giữa các feature, bảo đảm không có vòng mới (`statistic` không bị `attendance`, `leave`, `overtime` import trực tiếp, chỉ qua `RecomputeService`).
- [ ] Kiểm tra hiệu năng cron với dữ liệu giả lập (ví dụ 5.000 user) và chỉnh kích thước lô.
- [ ] Cập nhật đầy đủ `API_SPEC.md`, `DATABASE.md`, `ARCHITECTURE.md`, `CONTEXT.md` cho `holiday`, `leave`, `overtime`, `statistic`.
- [ ] Review bằng `/review-pr`, sửa các điểm vi phạm.
- [ ] Quyết định có bật luôn job dọn refresh token (Deferred P2) hay không.

**Xong khi:** test xanh, tài liệu khớp code, review không còn lỗi chặn.

---

## Rủi ro cần theo dõi giữa các phase

| Rủi ro | Phase | Cách giảm |
|---|---|---|
| Tính lại dây chuyền khi đổi đơn đầu năm | 4, 5 | Tính theo thứ tự thời gian, tối đa khoảng 365 dòng mỗi người |
| Cron lỡ khi app tắt | 2 | Bù ngày bị lỡ ở lần chạy kế tiếp |
| Số liệu tháng cũ đổi sau khi duyệt đơn quá khứ | 5 | Chấp nhận ở bản đầu; về sau có thể thêm khóa tháng đã chốt |
| Quên check-out bị trừ lương | 2 | HR sửa attendance, hệ thống tự tính lại |
| Nhiều instance cùng chạy cron | 2, 7 | MVP một instance; thêm khóa phân tán nếu scale ra |
