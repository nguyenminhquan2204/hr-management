# Role — Implementation Context
> Written: 2026-03-02 | Author: @dev

## Business Context
Role là tầng giữa trong hệ thống RBAC: Permission → Role → User.
Một Role gom nhiều Permission lại; User được gán Role để kế thừa tập quyền đó.
Role phải tồn tại trước khi User có thể được phân quyền (Phase 3).

## Technical Decisions

- **Role owns the ManyToMany**: Role có `@JoinTable` trên join table `permission_role`.
  Xóa Role là soft delete (`softDelete`): các row trong `permission_role` và `user_role` vẫn còn,
  `@SQLRestriction` chỉ ẩn Role đã xóa. Permission không bị xóa theo (không có `CascadeType`).
  Tên Role vẫn bị tính unique trên cả row đã xóa (tạo lại tên cũ trả 409).

- **Không thêm inverse side vào Permission.java**: Tránh circular reference trong JSON
  serialization và bảo vệ các test Permission đang pass. Quan hệ có thể navigate
  một chiều (Role → Permission) là đủ cho feature này.

- **`@Transactional` trên tất cả 5 methods** (kể cả read): `RoleResponse.fromEntity`
  gọi `role.getPermissions()` là LAZY collection — phải có Hibernate session mở.
  Khác với Permission (chỉ scalar fields), Role cần session suốt cả mapping bước.

- **`resolvePermissions()` private helper**:
  1. Dedup input bằng `.distinct()` để tránh false size-mismatch khi client gửi duplicate IDs
  2. Dùng `findAllById(uniqueIds)` — một query `IN (...)` thay vì N+1 `findById`
  3. So sánh size: nếu thiếu → tìm ID đầu tiên không có trong kết quả → throw `ResourceNotFoundException("Permission", ...)` (404)
  4. Empty list OK — tạo Role không có Permission là hợp lệ

- **PUT thay thế toàn bộ permissions**: `role.setPermissions(newList)` replace, không merge.
  JPA diff join table và issue INSERT/DELETE statements tương ứng.

## API Endpoints
| Method | Path                  | Description                    |
|--------|-----------------------|--------------------------------|
| GET    | /api/v1/roles         | Danh sách có phân trang        |
| GET    | /api/v1/roles/{id}    | Chi tiết một vai trò           |
| POST   | /api/v1/roles         | Tạo vai trò (kèm permissionIds)|
| PUT    | /api/v1/roles         | Cập nhật (id trong body)       |
| DELETE | /api/v1/roles/{id}    | Xóa vai trò                    |

## Dependencies
- Depends on: `permission` (reads Permission entities, uses PermissionRepository)
- Depended by: `user` (ManyToMany via `user_role` join table — Phase 3)

## Integration Test Notes
`@AfterEach` gọi `testDataFactory.deleteAllData()` (xóa cứng bằng SQL, đúng thứ tự FK).
Không dùng `repository.deleteAll()`: entity dùng soft delete nên hàng vẫn còn trong DB
và làm vỡ unique key ở test kế tiếp.

## Known Limitations
- ⚠️ GET list không có sort mặc định (client có thể truyền `sort=field,asc`).
- ⚠️ Sửa permission của Role qua API không nạp lại cache RBAC (`PermissionAuthorizationManager.loadCache()`
  chỉ chạy lúc khởi động và trong `PermissionSynchronizer`). Cần restart để có hiệu lực.
- ⚠️ `permissionIds` bắt buộc (`@NotNull`), danh sách rỗng được chấp nhận.
- ⚠️ Integration tests yêu cầu MySQL cấu hình trong `application-test.yml` (profile `test`, local `hr_management_test`).
  CI phải provision MySQL container.

## Refactor Log
_No changes yet._

- **Messages (ADR-006)**: errors use `LocalizedMessage` keys, success and validation texts are keys too. Add new texts to `messages.properties` and `messages_vi.properties` (PROJECT-RULES section 19).
