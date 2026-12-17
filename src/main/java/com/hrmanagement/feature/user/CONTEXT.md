# Feature Context: User

## Purpose
Quản lý người dùng trong hệ thống HR. User là entity trung tâm có hai mối quan hệ quan trọng:
- **ManyToOne → Company**: mỗi user thuộc về một công ty (nullable)
- **ManyToMany ↔ Role**: mỗi user có thể có nhiều vai trò (qua bảng `user_role`)

## Key Files
| File | Role |
|------|------|
| `User.java` | Entity với quan hệ Company + Role, audit fields |
| `UserRepository.java` | JPA repo: `existsByEmail`, `existsByEmailAndIdNot`, `findByEmail`, `clearCompany` |
| `UserSpecification.java` | `PredicateSpecification` cho filter: name/email/address (contains, không phân biệt hoa thường), ageFrom/ageTo, gender (ADR-004) |
| `UserService.java` | Interface: CRUD + filter có phân trang |
| `UserServiceImpl.java` | Impl: encode password khi tạo, resolve company/roles, soft delete, @Transactional |
| `UserController.java` | REST: `GET/POST/PUT/DELETE /api/v1/users` |
| `dto/CreateUserRequest.java` | Validation: name (2-100), email, password (tối thiểu 6) bắt buộc; avatar/companyId/roleIds optional |
| `dto/UpdateUserRequest.java` | Validation: id + name + email bắt buộc; không có password field; có avatar |
| `dto/UserFilterRequest.java` | Record chỉ chứa filter field (query param của `GET /users`) |
| `dto/UserResponse.java` | Nested records: `CompanyInfo(id,name)`, `RoleInfo(id,name)` |

## Business Rules
1. **Email unique**: kiểm tra khi tạo và cập nhật (dùng `existsByEmailAndIdNot` cho update)
2. **Password**: chỉ encode khi **tạo mới** — update KHÔNG thay đổi password
3. **Company (nullable)**: nếu `companyId = null` → user không thuộc công ty nào
4. **Roles (optional)**: nếu `roleIds = null/empty` → user có danh sách roles rỗng
5. **Resolve company/roles**: throw `ResourceNotFoundException` nếu id không tồn tại trong DB
6. **Email đổi được khi update**: email bắt buộc trong `UpdateUserRequest`, trùng email của user khác trả 409
7. **Xóa là soft delete**: `softDelete(deletedBy)`, revoke toàn bộ refresh token (`revokeAllByUserId`)
   và soft delete các bản ghi attendance của user (`softDeleteAllByUserId`)
8. **Email unique tính cả row đã xóa**: dùng lại email của user đã xóa trả 409
9. **`GET /users`**: mọi filter optional, kết hợp bằng AND; `page` bắt đầu từ 1, `size` mặc định 20, không sort mặc định

## Relationships
```
User --[ManyToOne]--> Company   (column: company_id, nullable)
User --[ManyToMany]--> Role     (join table: user_role)
```

## API Endpoints
| Method | URL | Description |
|--------|-----|-------------|
| GET | /api/v1/users | Lấy danh sách (phân trang + filter) |
| GET | /api/v1/users/{id} | Lấy theo id |
| POST | /api/v1/users | Tạo mới |
| PUT | /api/v1/users | Cập nhật (body có id) |
| DELETE | /api/v1/users/{id} | Xóa |

## Dependencies
- `CompanyRepository` — resolve company từ companyId
- `RoleRepository` — resolve roles từ roleIds
- `PasswordEncoder` — encode password khi tạo
- `AttendanceRepository` (feature `attendance`) và `RefreshTokenRepository` (feature `auth`), dùng khi xóa user.
  Hai feature này cũng phụ thuộc ngược lại vào `user`, tạo vòng phụ thuộc (xem PROJECT-STATUS, Deferred Issues)

- **Messages (ADR-006)**: errors use `LocalizedMessage` keys, success and validation texts are keys too. Add new texts to `messages.properties` and `messages_vi.properties` (PROJECT-RULES section 19).
