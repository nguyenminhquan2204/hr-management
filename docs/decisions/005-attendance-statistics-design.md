# ADR-005: Attendance Statistics (thiết kế, chưa code)

> Trạng thái: **DRAFT v3, chờ duyệt** | Cập nhật: 2026-12-14
> Mục tiêu: thống kê chấm công, làm thêm và nghỉ phép theo tháng / năm cho từng nhân viên.
> Quy tắc nghiệp vụ (giờ ca, nghỉ trưa, phép năm, giờ chạy cron) cấu hình bằng biến môi trường.
> Số liệu được **tính cuối ngày bằng cronjob và ghi vào DB**. API thống kê chỉ đọc từ DB.

---

## 1. Danh sách chỉ số

| # | Chỉ số | Định nghĩa | Kỳ | Phase có dữ liệu |
|---|---|---|---|---|
| 1 | Giờ làm thực tế | Thời gian có mặt **trong ca** (từ giờ bắt đầu đến giờ kết thúc ca), trừ nghỉ giữa ca | Tháng | 2 |
| 2 | Số giờ làm thêm | Tổng giờ OT của các đơn OT đã duyệt | Tháng | 6 |
| 3 | Giờ nghỉ có lương | Giờ nghỉ phép đã duyệt, đã phát sinh, còn phép để trừ | Tháng | 5 |
| 4 | Giờ nghỉ không lương | Nghỉ không lương đã duyệt, cộng mọi phút thiếu mà không có đơn nghỉ che (mục 3.5) | Tháng | 2 (phần thiếu giờ), 5 (đầy đủ) |
| 5 | Giờ phép còn lại | Phép được cấp + điều chỉnh trừ phép đã dùng | Năm | 4 |
| 6 | Số đơn nghỉ phép | Số đơn `APPROVED` được tạo trong kỳ | Tháng | 5 |
| 7 | Số lần đi muộn | Số ngày check-in sau giờ bắt đầu ca | Tháng | 2 |
| 8 | Số lần về sớm | Số ngày check-out trước giờ kết thúc ca | Tháng | 2 |

---

## 2. Cấu hình (biến môi trường)

Gom vào `AttendanceProperties` (đã có `workStartTime`) và thêm `LeaveProperties`.

| Property | Biến môi trường | Mặc định | Dùng cho |
|---|---|---|---|
| `app.attendance.work-start-time` | `ATTENDANCE_WORK_START_TIME` | `09:00` | Đầu ca, đi muộn (đã có) |
| `app.attendance.work-end-time` | `ATTENDANCE_WORK_END_TIME` | `18:00` | Cuối ca, về sớm, mốc OT |
| `app.attendance.break-start-time` | `ATTENDANCE_BREAK_START_TIME` | `12:00` | Nghỉ giữa ca |
| `app.attendance.break-end-time` | `ATTENDANCE_BREAK_END_TIME` | `13:00` | Nghỉ giữa ca |
| `app.attendance.working-days` | `ATTENDANCE_WORKING_DAYS` | `MON,TUE,WED,THU,FRI` | Ngày phải đi làm |
| `app.attendance.summary-cron` | `ATTENDANCE_SUMMARY_CRON` | `0 55 23 * * *` | Giờ chạy cron cuối ngày |
| `app.leave.annual-hours` | `LEAVE_ANNUAL_HOURS` | `96` (12 ngày x 8 giờ) | Phép năm mặc định |
| `app.leave.hour-step` | `LEAVE_HOUR_STEP` | `0.5` | Đơn nghỉ theo giờ phải là bội số của số giờ này |

- Giờ chuẩn mỗi ngày `S` = (cuối ca trừ đầu ca) trừ (nghỉ giữa ca). Mặc định 8 giờ (`standardHours()`).
- **Đơn vị tính là giờ làm việc** (số thực, ví dụ 7.5). Các chỗ ghi "phút" trong tài liệu này (công thức, cột `*_minutes`, response `*Minutes`) sẽ đổi sang giờ (`*Hours`) khi code từng phase. Phase 0 đã dùng giờ.
- Khi khởi động kiểm tra `work-start < break-start < break-end < work-end`. Sai thì app không chạy.
- Một ca cho cả công ty. Ca theo phòng ban hoặc theo người nằm ngoài phạm vi.
- Cron dùng múi giờ của bean `Clock` (`ClockConfig`).

---

## 3. Quy tắc tính

"Ngày làm việc" là ngày có trong `working-days` và **không phải ngày lễ** (bảng `holidays`, mục 5.1). Ngày không phải ngày làm việc: mọi số bằng 0, không tính vắng, không trừ phép.

### 3.1 Giờ làm thực tế (đã đổi so với bản đầu)
- Chỉ tính phần thời gian nằm **trong ca**: giao của `[check-in, check-out]` với `[work-start, work-end]`, rồi trừ phần giao với `[break-start, break-end]`.
- Check-in sớm hơn đầu ca và check-out muộn hơn cuối ca **không** được cộng. Muốn có giờ làm thêm thì phải có đơn OT đã duyệt (3.4).
- Ví dụ 1: in 08:50, out 18:10, nghỉ 12:00-13:00: trong ca 09:00-18:00 = 9h, trừ 1h nghỉ = **8h**.
- Ví dụ 2: in 09:20, out 18:00: 09:20-18:00 = 8h40, trừ 1h = **7h40**, và tính 1 lần đi muộn.
- Cần có **cả** check-in và check-out. Thiếu một trong hai: `worked = 0`, đánh dấu ngày chưa hoàn tất (3.5).

### 3.2 Số lần đi muộn
- Ngày làm việc có check-in và `check_in_time > work-start-time`.
- So sánh trực tiếp giờ check-in, không đọc cột `status`, để không lệch khi rule status đổi (Deferred P2).

### 3.3 Số lần về sớm
- Ngày làm việc có check-out và `check_out_time < work-end-time`.

### 3.4 Số giờ làm thêm
- **Chỉ dựa vào đơn OT** (bảng `overtime_requests`), không liên quan check-out thực tế.
- Chỉ tính đơn `APPROVED`, theo `work_date` của đơn.
- Đơn hợp lệ khi: `end_time > start_time`, cùng một ngày, không chồng đơn OT khác của người đó, số phút là bội số của `LEAVE_MINUTE_STEP`.
- **Ngày làm việc:** `start_time >= work-end-time` (OT sau giờ kết thúc ca).
- **Cuối tuần và ngày lễ:** được tạo đơn OT, khung giờ bất kỳ trong ngày.
- OT **không bù** cho phần thiếu giờ của chính ngày đó (đi muộn, về sớm vẫn bị tính nghỉ không lương, xem 3.5).
- Đơn OT tính vào ngày của nó khi cron chạy ngày đó.

### 3.5 Nghỉ có lương, nghỉ không lương và ngày bị tính nghỉ không lương
Với mỗi **ngày làm việc**, cron tính theo bảng:

| Tình huống | Kết quả |
|---|---|
| Có mặt đủ trong ca, không có đơn nghỉ | `worked` theo 3.1, không có nghỉ |
| Đơn nghỉ `APPROVED`, loại `PAID`, còn đủ phép | Phút nghỉ vào **nghỉ có lương** |
| Đơn nghỉ `APPROVED`, loại `PAID`, **hết phép** | Phần còn phép vào nghỉ có lương, **phần vượt vào nghỉ không lương** |
| Đơn nghỉ `APPROVED`, loại `UNPAID` | Vào nghỉ không lương |
| Đơn nghỉ chưa duyệt (`PENDING`), bị từ chối hoặc đã hủy | Coi như không có đơn |
| Phút trong ca không có mặt và **không có đơn nghỉ che**: vắng cả ngày, quên check-in hoặc check-out, đi muộn, về sớm | Vào **nghỉ không lương**, theo công thức bên dưới |

- Phép bị trừ theo thứ tự thời gian (ngày sớm trước). Số dư lúc xử lý ngày `d` = cấp + điều chỉnh trừ phép đã dùng trước ngày `d` trong năm.
- Công thức mỗi ngày làm việc: `unpaid_không_đơn = max(0, S trừ worked trừ phút_nghỉ_có_đơn)`, với `phút_nghỉ_có_đơn` là tổng phút nghỉ của đơn `APPROVED` (cả có lương và không lương, đã tính ở các dòng trên).
- Ví dụ (S = 480, không có đơn): vắng cả ngày = 480; quên check-out = 480 (vì `worked = 0`); đi muộn 20 phút (in 09:20, out 18:00) = 20.
- Ví dụ có đơn: nghỉ có lương nửa ngày (240) và đi làm đủ nửa còn lại thì `unpaid_không_đơn = 0`.
- Đi muộn và về sớm vẫn được đếm riêng ở `lateCount` và `earlyLeaveCount`.
- Cột `status = ON_LEAVE` của attendance (HR đặt tay) **không** dùng để tính. Nguồn duy nhất là đơn nghỉ.
- Đơn nghỉ được duyệt, hủy hoặc đổi **sau khi** cron đã chạy cho ngày đó: hệ thống tính lại các ngày bị ảnh hưởng (mục 6.3).

### 3.6 Số đơn nghỉ phép
- Đếm đơn `APPROVED` có `created_at` trong tháng. Không đếm đơn `PENDING`, `REJECTED`, `CANCELLED`.
- Đọc trực tiếp từ `leave_requests`, không cần cron.

### 3.7 Giờ phép còn lại (theo năm)
- `còn_lại = granted + adjusted trừ used`.
- `granted`, `adjusted`: từ sổ cái `leave_entitlements` của năm đó. Năm chưa có dòng `GRANT` thì `granted = app.leave.annual-minutes`.
- `used`: tổng `paid_leave_minutes` trong năm (từ bảng tổng hợp ngày, mục 5.3). Chỉ phần thực sự trừ phép.
- Sang năm mới **không chuyển phép**. Phép năm cũ còn dư không cộng vào năm mới, năm mới tính theo phép của năm mới.
- Số dư không bao giờ âm do duyệt đơn (phần vượt đã chuyển sang nghỉ không lương). `ADJUST` âm có thể làm số dư âm nếu HR chỉnh quá tay, API vẫn trả số âm.

---

## 4. API (tổng quan)

Chi tiết từng endpoint nằm ở phase tương ứng (mục 7). Quyền theo path + method (ADR-003).

| Nhóm | Endpoint | Quyền | Phase |
|---|---|---|---|
| Thống kê | `GET /api/v1/statistics/attendance/me?month=yyyy-MM` | mọi role | 3 |
| Thống kê | `GET /api/v1/statistics/attendance/users/{userId}?month=yyyy-MM` | MANAGER, HR, SUPER_ADMIN | 3 |
| Tính lại | `POST /api/v1/statistics/attendance/recompute` (body: userId tùy chọn, from, to) | HR, SUPER_ADMIN | 2 |
| Ngày lễ | `/api/v1/holidays` (CRUD) | HR, SUPER_ADMIN (xem: mọi role) | 1 |
| Phép năm | `/api/v1/leave-entitlements` (cấp, điều chỉnh, xem sổ cái) | HR, SUPER_ADMIN | 4 |
| Đơn nghỉ | `/api/v1/leave-requests` (tạo, xem, hủy, duyệt, từ chối) | tạo và hủy: mọi role; duyệt: HR, MANAGER, SUPER_ADMIN (xem quy tắc bên dưới) | 5 |
| Đơn OT | `/api/v1/overtime-requests` (tạo, xem, hủy, duyệt, từ chối) | tạo và hủy: mọi role; duyệt: HR, MANAGER, SUPER_ADMIN (cùng quy tắc) | 6 |

- `month` định dạng `yyyy-MM`, mặc định tháng hiện tại. Sai định dạng trả 400. `userId` không có trả 404.
- `/me` lấy user id từ JWT (`SecurityUtil.getCurrentUserId()`), không nhận `userId` từ client.
- Ai cũng được tạo đơn nghỉ, **kể cả cho ngày đã qua**. Đơn cho ngày đã qua phải được duyệt, khi duyệt hệ thống tính lại các ngày đó (6.3).
- Duyệt đơn của nhân viên: HR, MANAGER (và SUPER_ADMIN). Đơn của HR hoặc MANAGER: **SUPER_ADMIN duyệt**. Không ai tự duyệt đơn của mình. Quy tắc này kiểm tra trong service vì RBAC chỉ phân quyền theo path.

### Response thống kê (record `AttendanceStatisticsResponse`)

```json
{
  "userId": 4,
  "month": "2026-12",
  "year": 2026,
  "asOfDate": "2026-12-13",
  "workedMinutes": 9840,
  "overtimeMinutes": 180,
  "paidLeaveMinutes": 960,
  "unpaidLeaveMinutes": 480,
  "remainingLeaveMinutes": 3840,
  "leaveRequestCount": 2,
  "lateCount": 3,
  "earlyLeaveCount": 1,
  "incompleteDays": 1
}
```

- Đơn vị là **phút**. `remainingLeaveMinutes` theo năm, các trường khác theo tháng.
- `asOfDate`: ngày cuối cùng cron đã tính cho người này. Số liệu của hôm nay chưa có cho tới khi cron chạy (câu hỏi N5).
- Trường của phase chưa làm trả `null` (không trả 0, để client không hiểu nhầm là "không nghỉ").

---

## 5. Thay đổi schema

Bảng nghiệp vụ (`holidays`, `leave_entitlements`, `leave_requests`, `overtime_requests`) `extends BaseEntity` (audit + xóa mềm theo `DATABASE.md`).

### 5.1 `holidays` (phase 1)
| Cột | Kiểu | Ghi chú |
|---|---|---|
| holiday_date | DATE, NOT NULL | Duy nhất (trong số bản ghi chưa xóa) |
| name | VARCHAR(255), NOT NULL | Ví dụ "Quốc khánh" |

Một ngày lễ là cả ngày. Lễ nửa ngày chưa hỗ trợ.

### 5.2 `leave_requests` (phase 5)
| Cột | Kiểu | Ghi chú |
|---|---|---|
| user_id | BIGINT FK, NOT NULL | Người nghỉ |
| type | VARCHAR(20) | `PAID`, `UNPAID` |
| duration_type | VARCHAR(20) | `FULL_DAY`, `HALF_DAY`, `RANGE` |
| from_date / to_date | DATE, NOT NULL | Ngày bắt đầu và ngày kết thúc. `to_date >= from_date` |
| half_day_session | VARCHAR(20) | `MORNING` hoặc `AFTERNOON`, chỉ khi `HALF_DAY` |
| from_time / to_time | TIME | Giờ bắt đầu (ở `from_date`) và giờ kết thúc (ở `to_date`), chỉ khi `RANGE` |
| status | VARCHAR(20) | `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED` |
| reason | VARCHAR(500) | |
| decided_by / decided_at | BIGINT / DATETIME(6) | Người duyệt, null khi `PENDING` |

Cách chọn:
- `FULL_DAY`: chọn khoảng ngày `from_date` đến `to_date`, mỗi ngày làm việc trong khoảng nghỉ `S` phút.
- `HALF_DAY`: chỉ một ngày (`from_date = to_date`) và chọn buổi sáng hoặc chiều. Nghỉ `S/2` phút.
- `RANGE` (nghỉ từ a đến b, theo giờ): nhân viên chọn ngày giờ bắt đầu và ngày giờ kết thúc, **hệ thống tự tính số phút nghỉ**. Với mỗi ngày làm việc `d` trong khoảng: bắt đầu là `from_time` nếu `d = from_date`, ngược lại là đầu ca; kết thúc là `to_time` nếu `d = to_date`, ngược lại là cuối ca. Số phút ngày đó = phần giao với ca, trừ phần giao với nghỉ giữa ca.
- Ví dụ: từ 15/12 14:00 đến 17/12 11:00: ngày 15 = 14:00-18:00 = 240 phút, ngày 16 = 480 phút, ngày 17 = 09:00-11:00 = 120 phút, tổng **840 phút**.
- `from_time` và `to_time` phải nằm trong ca, bội số của `LEAVE_MINUTE_STEP`. Cùng ngày thì `to_time > from_time`.
- `FULL_DAY` nhiều ngày giống `RANGE` từ đầu ca ngày đầu tới cuối ca ngày cuối, chỉ là kiểu chọn nhanh trên giao diện.
- Ngày lễ và cuối tuần trong khoảng bị bỏ qua (không tốn phép).
- Không cho hai đơn `PENDING` hoặc `APPROVED` chồng nhau về ngày và giờ của cùng người.

Index: `(user_id, from_date, to_date)`, `(user_id, created_at)`.

### 5.3 `leave_entitlements` (phase 4, sổ cái phép năm)
| Cột | Kiểu | Ghi chú |
|---|---|---|
| user_id | BIGINT FK, NOT NULL | |
| year | INT, NOT NULL | |
| kind | VARCHAR(20) | `GRANT` (cấp), `ADJUST` (điều chỉnh) |
| minutes | INT, NOT NULL | `ADJUST` có thể âm |
| note | VARCHAR(255) | Bắt buộc với `ADJUST` |

Chỉ thêm dòng, không sửa. `created_by` cho biết ai chỉnh.

### 5.4 `overtime_requests` (phase 6)
| Cột | Kiểu | Ghi chú |
|---|---|---|
| user_id | BIGINT FK, NOT NULL | |
| work_date | DATE, NOT NULL | |
| start_time / end_time | TIME, NOT NULL | `start_time >= work-end-time`, `end_time > start_time` |
| status | VARCHAR(20) | `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED` |
| reason | VARCHAR(500) | |
| decided_by / decided_at | BIGINT / DATETIME(6) | |

Index: `(user_id, work_date)`.

### 5.5 `attendance_daily_summaries` (phase 2, kết quả của cronjob)
| Cột | Kiểu | Ghi chú |
|---|---|---|
| user_id | BIGINT FK, NOT NULL | |
| work_date | DATE, NOT NULL | `UNIQUE (user_id, work_date)` |
| day_type | VARCHAR(20) | `WORKDAY`, `WEEKEND`, `HOLIDAY` |
| worked_hours | DOUBLE, NOT NULL | 3.1 (đã code phase 2, đơn vị giờ) |
| overtime_hours | DOUBLE, NOT NULL | 3.4 |
| paid_leave_hours | DOUBLE, NOT NULL | Phần thực sự trừ phép |
| unpaid_leave_hours | DOUBLE, NOT NULL | Gồm cả ngày bị tính nghỉ không lương |
| is_late / is_early_leave / is_incomplete | BOOLEAN, NOT NULL | |
| computed_at | DATETIME(6), NOT NULL | Lần tính gần nhất |

- Đây là **dữ liệu dẫn xuất**, tính lại được bất cứ lúc nào. Không `extends BaseEntity`, không xóa mềm, ghi đè (upsert) khi tính lại. Giống ngoại lệ của `refresh_tokens` trong `DATABASE.md`.
- Chỉ tạo bản ghi cho người dùng đang tồn tại và từ ngày tạo tài khoản trở đi.
- Index `(user_id, work_date)` (unique) đủ cho truy vấn theo tháng và năm.

---

## 6. Cronjob cuối ngày

### 6.1 Chạy thế nào
- `@Scheduled(cron = "${app.attendance.summary-cron}")`, mặc định 23:55 mỗi ngày. Bật `@Scheduled` mới, đồng thời có thể bật luôn job dọn refresh token (đang bị comment, Deferred P2).
- Với ngày cần tính, lặp qua mọi user chưa xóa, tính bằng `DailySummaryCalculator` (hàm thuần), ghi `upsert`.
- **Idempotent:** chạy lại cho cùng ngày cho kết quả như cũ.
- **Bù ngày bị lỡ** (app tắt lúc 23:55): mỗi lần chạy tính từ ngày sau `max(work_date)` đã có tới hôm nay. Lần đầu tiên chỉ tính hôm nay.
- Chạy theo lô (ví dụ 200 user mỗi transaction), một user lỗi chỉ bị log và bỏ qua, không làm hỏng cả lô.
- MVP một instance. Nếu chạy nhiều instance cần khóa phân tán (ví dụ ShedLock), ghi vào Scalability Notes.

### 6.2 Ghi log
- Log INFO: ngày, số user đã tính, số lỗi, thời gian chạy. Không log dữ liệu cá nhân.

### 6.3 Khi nào tính lại (ngoài cron)
Tính lại các ngày đã qua của user bị ảnh hưởng, **theo thứ tự thời gian** (vì phép bị trừ dồn):

| Sự kiện | Phạm vi tính lại |
|---|---|
| Duyệt, từ chối, hủy đơn nghỉ đã có ngày trong quá khứ | Từ ngày sớm nhất của đơn tới hôm qua |
| Thêm `ADJUST` hoặc `GRANT` | Từ 01/01 của năm đó tới hôm qua |
| Duyệt, hủy đơn OT | Ngày của đơn (nếu đã qua) |
| Thêm, xóa ngày lễ | Ngày lễ đó |
| HR sửa bản ghi chấm công của ngày đã qua | Ngày đó |
| HR gọi `POST .../recompute` | Khoảng tùy chọn |

Hôm nay không cần tính lại, cron cuối ngày sẽ lo.

---

## 7. Các phase

Mỗi phase merge riêng, có test, cập nhật tài liệu và `PROJECT-STATUS.md`. Phase sau dựa trên phase trước.

### Phase 0: Cấu hình nền (không đổi schema)
- Thêm các property mục 2 vào `AttendanceProperties` và `LeaveProperties`, kiểm tra thứ tự giờ khi khởi động.
- Cập nhật `application.example.yml` với tên biến môi trường.
- **Test:** unit test validation cấu hình (thứ tự giờ sai thì lỗi, mặc định đúng).
- **Xong khi:** app khởi động với config mặc định và từ chối config sai.

### Phase 1: Ngày lễ và lịch làm việc
- Bảng `holidays`, CRUD `/api/v1/holidays` (HR, SUPER_ADMIN ghi; mọi role xem).
- `WorkCalendar` (service): `isWorkingDay(date)`, `workingDaysBetween(from, to)`, `standardHours()`.
- Permission mới trong `PermissionCatalog` (module `HOLIDAY`), cập nhật `DATABASE.md`, `API_SPEC.md`.
- **Test:** unit cho `WorkCalendar` (cuối tuần, ngày lễ giữa tuần), CRUD, trùng ngày trả 409, 401/403.
- **Xong khi:** hỏi được một ngày có phải ngày làm việc hay không.

### Phase 2: Bảng tổng hợp ngày + cronjob (chỉ chấm công)
- Bảng `attendance_daily_summaries` (5.5), `DailySummaryCalculator` (hàm thuần).
- Tính: `worked` (3.1), `is_late`, `is_early_leave`, `is_incomplete`, và mọi phút thiếu thành `unpaid` theo công thức 3.5 (ở phase này chưa có đơn nghỉ nên `unpaid = S trừ worked`).
- Cronjob 6.1 với bù ngày lỡ, idempotent. `POST /statistics/attendance/recompute`.
- Nối vào việc HR sửa chấm công (6.3).
- **Test:** unit cho calculator (các ví dụ 3.1: sớm, muộn, biên đúng 09:00 và 18:00, qua nghỉ trưa, thiếu check-out, ngày lễ, cuối tuần). Integration cho cron bằng `Clock` cố định, chạy hai lần cho cùng kết quả.
- **Xong khi:** sau cron, bảng có đúng số liệu chỉ số 1, 7, 8 và phần thiếu giờ của chỉ số 4.

### Phase 3: Endpoint thống kê
- `GET /statistics/attendance/me` và `/users/{userId}`, `AttendanceStatisticsResponse`, tổng hợp bằng một query `SUM` trên bảng 5.5.
- Trường chưa có dữ liệu (OT, nghỉ có lương, phép còn lại, số đơn) trả `null`.
- Permission `STATISTIC` mới, cập nhật `API_SPEC.md`.
- **Test:** integration (happy path, tháng không có dữ liệu, `month` sai 400, `userId` không có 404, 401, USER gọi `/users/{id}` 403).
- **Xong khi:** có thể xem 3 chỉ số đầu tiên qua API.

### Phase 4: Phép năm (sổ cái)
- Bảng `leave_entitlements`, API cấp và điều chỉnh (HR, SUPER_ADMIN), xem sổ cái.
- `LeaveBalanceService`: `granted`, `adjusted`, mặc định `annual-minutes`, không chuyển phép sang năm sau.
- Nối `ADJUST` / `GRANT` vào tính lại (6.3). Thêm `remainingLeaveMinutes` vào thống kê.
- **Test:** unit cho số dư (có và không có dòng `GRANT`, `ADJUST` âm, năm mới không cộng dồn).
- **Xong khi:** chỉ số 5 hiện đúng (lúc này `used = 0`).

### Phase 5: Đơn nghỉ phép
- Bảng `leave_requests` (5.2), API tạo, xem, hủy, duyệt, từ chối. Người duyệt: HR, MANAGER, không tự duyệt.
- `LeaveMinutesCalculator` (hàm thuần): đổi đơn `FULL_DAY` / `HALF_DAY` / `RANGE` thành phút theo từng ngày, bỏ cuối tuần và ngày lễ.
- Mở rộng `DailySummaryCalculator` theo bảng 3.5: trừ phép trước, hết phép thì phần vượt thành nghỉ không lương, đơn chưa duyệt thì thành nghỉ không lương.
- Tính lại khi duyệt, từ chối, hủy (6.3). Thêm `paidLeaveMinutes`, `unpaidLeaveMinutes` đầy đủ, `leaveRequestCount` (chỉ `APPROVED`).
- **Test:** unit cho cả hai calculator (nhiều ngày qua cuối tuần và ngày lễ, nửa ngày, theo giờ, hết phép giữa đơn, thứ tự trừ phép, đơn vắt qua tháng tính theo từng tháng); integration cho luồng duyệt và tính lại; 403 khi USER duyệt, 400 khi tự duyệt, 409 khi chồng đơn.
- **Xong khi:** chỉ số 3, 4, 5 (used), 6 đúng.

### Phase 6: Đơn OT
- Bảng `overtime_requests` (5.4), API tạo, xem, hủy, duyệt, từ chối (HR, MANAGER).
- Kiểm tra: sau `work-end-time`, không chồng đơn, bội số của bước phút.
- Đưa `overtime_minutes` vào calculator và thống kê (chỉ số 2). Tính lại khi duyệt hoặc hủy.
- **Test:** unit cho validation đơn và cộng OT; integration cho luồng duyệt.
- **Xong khi:** đủ 8 chỉ số.

### Phase 7: Hoàn thiện
- Chạy toàn bộ test với MySQL, sửa lỗi.
- Cập nhật `API_SPEC.md`, `DATABASE.md`, `ARCHITECTURE.md` (3 feature mới `holiday`, `leave`, `overtime`, `statistic` và sơ đồ phụ thuộc), `CONTEXT.md` cho từng feature, `PROJECT-STATUS.md`.
- Review bằng `/review-pr`, kiểm tra không có vòng phụ thuộc mới.

---

## 8. Cấu trúc code

```
feature/
├── holiday/        # Holiday, WorkCalendar
├── leave/          # LeaveRequest, LeaveEntitlement, LeaveBalanceService, LeaveMinutesCalculator
├── overtime/       # OvertimeRequest
└── statistic/      # AttendanceDailySummary, DailySummaryCalculator, DailySummaryJob, StatisticController
```

- Phụ thuộc: `holiday` không phụ thuộc ai. `leave`, `overtime` phụ thuộc `user`, `holiday`. `statistic` phụ thuộc `attendance`, `leave`, `overtime`, `holiday`, `user` (chỉ đọc). Không feature nào phụ thuộc ngược `statistic` qua repository, các module gọi `RecomputeService` (interface) khi cần tính lại. Phụ thuộc này cần giữ một chiều, kiểm tra ở review phase 7.
- Module khác gọi nhau qua **service interface**, không dùng repository của module khác (tránh lặp lỗi đã ghi ở Deferred Issues).
- Phép tính nằm trong calculator thuần (nhận dữ liệu và config, trả số) để unit test không cần DB.

---

## 9. Rủi ro và giới hạn

- **Một cặp check-in/out mỗi ngày** (unique `(user_id, work_date)`). Nếu sau này có nhiều lượt vào/ra trong ngày, công thức 3.1 phải đổi.
- **Mọi phút thiếu không có đơn bị tính nghỉ không lương** (vắng, quên check-in/out, đi muộn, về sớm). Quy tắc này ảnh hưởng tiền lương, nên cần cho HR sửa bản ghi chấm công và hệ thống tự tính lại (6.3). Vì nhân viên được tạo đơn cho ngày đã qua (xin bù), số liệu tháng cũ có thể đổi sau khi duyệt. Nên có thông báo cho nhân viên (ngoài phạm vi ADR này).
- **Tính lại dây chuyền:** đổi một đơn nghỉ ở đầu năm làm đổi cách trừ phép các ngày sau. Tính lại theo thứ tự thời gian, tối đa khoảng 365 dòng cho một người, chấp nhận được.
- **Đơn nghỉ duyệt trễ:** đơn duyệt sau ngày nghỉ sẽ đổi số liệu tháng cũ. Nếu sau này có chốt công / chốt lương, cần khóa tháng đã chốt (chưa làm).
- **Múi giờ:** `LocalTime` / `LocalDate` theo giờ server, như module attendance hiện tại.
- **Quyền riêng tư:** MANAGER xem được mọi người, chưa lọc theo phòng ban (RBAC theo path).
- **Cron một instance:** xem 6.1.

---

## 10. Câu hỏi

### Đã chốt (2026-12-14)

| # | Nội dung | Quyết định |
|---|---|---|
| N1 | Phần thiếu giờ không có đơn | Tính nghỉ không lương (đã đưa vào 3.5) |
| N2 | Loại đơn | Nhân viên chọn `PAID` hoặc `UNPAID`; `PAID` trừ phép, hết phép phần vượt thành không lương |
| N3 | Đơn nghỉ theo giờ | Chọn khoảng từ a đến b, hệ thống tự tính số phút (5.2, kiểu `RANGE`) |
| N4 | OT cuối tuần, ngày lễ | Được tạo đơn, khung giờ bất kỳ; ngày làm việc chỉ sau giờ kết thúc ca |
| N6 | Đơn cho ngày đã qua | Cho phép, ai cũng tạo được, cần duyệt rồi tính lại |
| N7 | Người duyệt | HR, MANAGER duyệt đơn nhân viên; đơn của HR, MANAGER do SUPER_ADMIN duyệt; không tự duyệt |

### Còn mở

| # | Câu hỏi | Mặc định |
|---|---|---|
| N5 | Thống kê có cần số liệu của hôm nay (cron chưa chạy) không? | Không, trả `asOfDate` |
| N8 | Đơn của SUPER_ADMIN do ai duyệt? | SUPER_ADMIN khác; nếu hệ thống chỉ có một người thì không duyệt được |
| N9 | Xác nhận cách hiểu N3: "từ a đến b" là ngày giờ bắt đầu đến ngày giờ kết thúc | Đúng |

---

## 11. Tài liệu cần cập nhật (theo từng phase)

- `docs/API_SPEC.md`, `docs/DATABASE.md`, `docs/ARCHITECTURE.md`.
- `PermissionCatalog` và mục "Role → Permission Mapping" trong `DATABASE.md`.
- `application.example.yml` (property và biến môi trường).
- `CONTEXT.md` cho `holiday`, `leave`, `overtime`, `statistic`; `PROJECT-STATUS.md`.
