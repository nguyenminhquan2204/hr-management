# API Specification

> All endpoints return the `ApiResponse<T>` wrapper: `statusCode`, `message`, and either `data` (success)
> or `error` / `details` (failure). Fields that are null are left out of the JSON. There is no `timestamp` field.
> Update this file whenever endpoints change.

---

## Base URL

```
Development: http://localhost:8686/api/v1
Production:  https://hr-management.example.com/api/v1  (placeholder host from OpenAPIConfig)
```

---

## Language (i18n)

Send the `Accept-Language` header to choose the language of `message` and `details` in every response (ADR-006).

| Header | Language |
|--------|----------|
| `vi`, `vi-VN` | Vietnamese |
| `en`, missing, or any other language | English (default) |

- Applies to success messages, all errors (400, 401, 403, 404, 409, 500) and validation `details`.
- Only the text is translated. Field names in `details` (`name: ...`), JSON keys, enum values and `error` ("Bad Request") stay English.
- The examples in this file show the English text.
- Browser clients: `Accept-Language` is allowed by CORS.

---

## Authentication

All endpoints require JWT in `Authorization: Bearer <accessToken>` header,
except those marked 🔓 (listed in the `SecurityConfig` WHITELIST). 🔑 = authenticated with the `X-API-Key` header instead of a JWT.

**Authorization (RBAC):** every 🔒 endpoint is also checked by `PermissionAuthorizationManager`. The JWT `roles`
claim must contain a role that has a permission with the same HTTP method and API path (Ant pattern).
Failures return the standard error body:
| Status | When |
|--------|------|
| 401 | Missing, invalid or expired JWT ("Invalid or expired token", translated by `Accept-Language`) |
| 403 | No role of the user has a matching permission ("You do not have permission to access this resource", translated) |

**Pagination:** list endpoints use Spring `Pageable`: `page` (1-based), `size` (default 20), `sort` (`field,asc|desc`, no default sort).

**Delete is a soft delete.** `DELETE` endpoints keep the row and set `deletedAt` / `deletedBy`; the record
then returns 404 and disappears from lists. Re-using a deleted unique value (email, company name, role name)
returns 409. See `docs/DATABASE.md`, "Audit Columns".

---

## 1. Auth

### POST /auth/login 🔓

Login and receive tokens.

**Request Body:**
```json
{
  "email": "admin@example.com",
  "password": "password123"
}
```

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "accessToken": "eyJ...",
    "refreshToken": "eyJ..."
  },
  "message": "Login successful"
}
```

**Also sets cookie:**
```
Set-Cookie: refresh_token=eyJ...;
            HttpOnly; Secure; SameSite=Lax;
            Path=/api/v1/auth; Max-Age=259200
```

**Errors:**
| Status | When |
|--------|------|
| 400 | Missing email or password |
| 401 | Invalid credentials ("Invalid email or password") |

---

### POST /auth/register 🔓

Register a new user account.

**Request Body:**
```json
{
  "name": "Nguyen Van A",
  "email": "user@example.com",
  "password": "password123",
  "age": 25,
  "gender": "MALE",
  "address": "Ho Chi Minh City"
}
```

**Success Response (201):**
```json
{
  "statusCode": 201,
  "data": {
    "id": 1,
    "name": "Nguyen Van A",
    "email": "user@example.com",
    "age": 25,
    "gender": "MALE",
    "address": "Ho Chi Minh City",
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "Registration successful"
}
```

**Errors:**
| Status | When |
|--------|------|
| 400 | Validation failed (name 2-100 chars, valid email, password 8-100 chars, age 1-150, address max 255) |
| 409 | Email already exists |

**Note:** the new user has no company and no role, so it has no RBAC permission until an admin assigns a role.

---

### POST /auth/refresh 🔓

Get new access token using refresh token.

**Sources (backend checks in order):**
1. Cookie `refresh_token` (SPA — browser sends automatically)
2. Request body `refreshToken` (Mobile — sends explicitly)

**Request Body (mobile only):**
```json
{
  "refreshToken": "eyJ..."
}
```

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "accessToken": "eyJ...(new)",
    "refreshToken": "eyJ...(new)"
  },
  "message": "Token refreshed successfully"
}
```

Also sets new `refresh_token` cookie (replaces old one). The old refresh token is revoked (rotation).
The cookie `Max-Age` is 3 days while the token itself lives as long as `jwt.refresh-expiration` (7 days in the example config).

**Errors:**
| Status | When |
|--------|------|
| 401 | No refresh token provided |
| 401 | Refresh token unknown, expired or revoked |

---

### POST /auth/logout 🔓*

Invalidate refresh token and clear cookie.

**Request:** No body needed. The refresh token is read from the `refresh_token` cookie only (not from the Authorization header).
Without the cookie it still returns 200 and clears the cookie.

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": null,
  "message": "Logout successful"
}
```

**Also clears cookie:**
```
Set-Cookie: refresh_token=; Max-Age=0; Path=/api/v1/auth
```

**Errors:**
| Status | When |
|--------|------|
| 401 | Cookie holds an unknown refresh token (the cookie is then NOT cleared) |

---

### GET /auth/me 🔓*

Get current logged-in user info.

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "id": 1,
    "name": "Nguyen Van A",
    "email": "user@example.com",
    "age": 25,
    "gender": "MALE",
    "address": "Ho Chi Minh City",
    "avatar": null,
    "company": {
      "id": 1,
      "name": "TechCorp"
    },
    "roles": [
      { "id": 1, "name": "SUPER_ADMIN" }
    ],
    "createdAt": "20xx-02-28T10:00:00Z",
    "updatedAt": null
  },
  "message": "Success"
}
```

**Errors:**
| Status | When |
|--------|------|
| 401 | Invalid or expired JWT. With no token at all the path is still permitAll and the JWT principal is null, so the controller fails with a NullPointerException that the catch-all handler turns into 500 (read from code, not run) |
| 404 | User of the token no longer exists (for example soft deleted) |

---

## 2. Users

### GET /users 🔒

List users with pagination and optional filters (all filters are optional and combined with AND).

**Query Parameters:**
| Param | Type | Default | Description |
|-------|------|---------|-------------|
| page | int | 1 | Page number (1-based) |
| size | int | 20 | Items per page (Spring default) |
| sort | string | none | Sort field and direction, for example `id,asc` |
| name | string | | Contains, case-insensitive |
| email | string | | Contains, case-insensitive |
| address | string | | Contains, case-insensitive |
| ageFrom | int | | Minimum age |
| ageTo | int | | Maximum age |
| gender | string | | `MALE`, `FEMALE` or `OTHER` (other values: 400) |

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "meta": {
      "page": 1,
      "pageSize": 10,
      "pages": 5,
      "total": 50
    },
    "result": [
      {
        "id": 1,
        "name": "Nguyen Van A",
        "email": "user@example.com",
        "age": 25,
        "gender": "MALE",
        "address": "Ho Chi Minh City",
        "avatar": null,
        "company": { "id": 1, "name": "TechCorp" },
        "roles": [{ "id": 1, "name": "ADMIN" }],
        "createdAt": "20xx-02-28T10:00:00Z",
        "updatedAt": null
      }
    ]
  },
  "message": "Users retrieved successfully"
}
```

---

### GET /users/{id} 🔒

Get a single user by ID.

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "id": 1,
    "name": "Nguyen Van A",
    "email": "user@example.com",
    "age": 25,
    "gender": "MALE",
    "address": "Ho Chi Minh City",
    "avatar": null,
    "company": { "id": 1, "name": "TechCorp" },
    "roles": [{ "id": 1, "name": "ADMIN" }],
    "createdAt": "20xx-02-28T10:00:00Z",
    "updatedAt": null
  },
  "message": "User retrieved successfully"
}
```

**Errors:**
| Status | When |
|--------|------|
| 404 | User not found |

---

### POST /users 🔒

Create a new user (admin operation — assigns company and roles).

**Request Body:**
```json
{
  "name": "Tran Thi B",
  "email": "tran@example.com",
  "password": "password123",
  "age": 30,
  "gender": "FEMALE",
  "address": "Ha Noi",
  "avatar": null,
  "companyId": 1,
  "roleIds": [3, 5]
}
```

Validation: `name` 2-100 chars, `email` valid, `password` min 6 chars, `age` 1-150, `address` max 255.
`avatar`, `companyId`, `roleIds`, `age`, `gender`, `address` are optional.

**Success Response (201):** (also sets a `Location: /api/v1/users/{id}` header)
```json
{
  "statusCode": 201,
  "data": {
    "id": 2,
    "name": "Tran Thi B",
    "email": "tran@example.com",
    "age": 30,
    "gender": "FEMALE",
    "address": "Ha Noi",
    "avatar": null,
    "company": { "id": 1, "name": "TechCorp" },
    "roles": [
      { "id": 3, "name": "HR" },
      { "id": 5, "name": "USER" }
    ],
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "User created successfully"
}
```

**Errors:**
| Status | When |
|--------|------|
| 400 | Validation failed |
| 404 | Company or Role not found |
| 409 | Email already exists |

---

### PUT /users 🔒

Update an existing user.

**Request Body:**
```json
{
  "id": 2,
  "name": "Tran Thi B Updated",
  "email": "tran@example.com",
  "age": 31,
  "gender": "FEMALE",
  "address": "Da Nang",
  "companyId": 2,
  "roleIds": [3]
}
```

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "id": 2,
    "name": "Tran Thi B Updated",
    "email": "tran@example.com",
    "age": 31,
    "gender": "FEMALE",
    "address": "Da Nang",
    "avatar": null,
    "company": { "id": 2, "name": "FPT Software" },
    "roles": [{ "id": 3, "name": "HR" }],
    "updatedAt": "20xx-02-28T11:00:00Z"
  },
  "message": "User updated successfully"
}
```

**Errors:**
| Status | When |
|--------|------|
| 400 | Validation failed (`id`, `name` and `email` are required) |
| 404 | User, Company, or Role not found |
| 409 | Email already used by another user |

**Note:** `email` is required and can be changed. `password` cannot be changed through this endpoint.
`companyId` / `roleIds` / `avatar` are replaced with the values sent (null clears the company, empty list clears the roles).

---

### DELETE /users/{id} 🔒

Soft delete a user. Also revokes all their refresh tokens and soft deletes their attendance records.

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": null,
  "message": "User deleted successfully"
}
```

**Errors:**
| Status | When |
|--------|------|
| 404 | User not found |

---

## 3. Companies

### GET /companies 🔒

List all companies with pagination.

**Query Parameters:** same as `/users` (page, size, sort)

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "meta": { "page": 1, "pageSize": 10, "pages": 2, "total": 15 },
    "result": [
      {
        "id": 1,
        "name": "TechCorp",
        "description": "Education platform",
        "address": "Ho Chi Minh City",
        "logo": "/logos/techcorp.png",
        "createdAt": "20xx-01-01T00:00:00Z",
        "updatedAt": null
      }
    ]
  },
  "message": "Companies retrieved successfully"
}
```

---

### GET /companies/{id} 🔒

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "id": 1,
    "name": "TechCorp",
    "description": "Education platform",
    "address": "Ho Chi Minh City",
    "logo": "/logos/techcorp.png",
    "createdAt": "20xx-01-01T00:00:00Z",
    "updatedAt": null
  },
  "message": "Company retrieved successfully"
}
```

**Errors:**
| Status | When |
|--------|------|
| 404 | Company not found |

---

### POST /companies 🔒

**Request Body:**
```json
{
  "name": "FPT Software",
  "description": "IT outsourcing",
  "address": "Ha Noi",
  "logo": "/logos/fpt.png"
}
```

**Success Response (201):**
```json
{
  "statusCode": 201,
  "data": {
    "id": 2,
    "name": "FPT Software",
    "description": "IT outsourcing",
    "address": "Ha Noi",
    "logo": "/logos/fpt.png",
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "Company created successfully"
}
```

**Errors:**
| Status | When |
|--------|------|
| 400 | Validation failed (blank name) |
| 409 | Company name already exists |

---

### PUT /companies 🔒

**Request Body:**
```json
{
  "id": 2,
  "name": "FPT Software Updated",
  "description": "Technology services",
  "address": "Da Nang",
  "logo": "/logos/fpt-new.png"
}
```

**Success Response (200):** same structure as POST.

**Errors:**
| Status | When |
|--------|------|
| 400 | Validation failed |
| 404 | Company not found |
| 409 | Company name already used by another company |

---

### DELETE /companies/{id} 🔒

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": null,
  "message": "Company deleted successfully"
}
```

**Errors:**
| Status | When |
|--------|------|
| 404 | Company not found |

**Note:** Deleting a company sets `company_id = null` on all associated users (does NOT delete users).

---

## 4. Roles

### GET /roles 🔒

List all roles with pagination.

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "meta": { "page": 1, "pageSize": 10, "pages": 1, "total": 5 },
    "result": [
      {
        "id": 1,
        "name": "ADMIN",
        "description": "Full system access",
        "permissions": [
          { "id": 1, "name": "CREATE_USER", "apiPath": "/api/v1/users", "method": "POST", "module": "USER" },
          { "id": 4, "name": "VIEW_USERS", "apiPath": "/api/v1/users", "method": "GET", "module": "USER" }
        ],
        "createdAt": "20xx-01-01T00:00:00Z",
        "updatedAt": null
      }
    ]
  },
  "message": "Roles retrieved successfully"
}
```

---

### GET /roles/{id} 🔒

**Success Response (200):** single role with permissions array (same structure as list item above).

**Errors:**
| Status | When |
|--------|------|
| 404 | Role not found |

---

### POST /roles 🔒

**Request Body:**
```json
{
  "name": "HR",
  "description": "Human resources management",
  "permissionIds": [1, 2, 4, 8]
}
```

**Success Response (201):**
```json
{
  "statusCode": 201,
  "data": {
    "id": 3,
    "name": "HR",
    "description": "Human resources management",
    "permissions": [
      { "id": 1, "name": "CREATE_USER", "apiPath": "/api/v1/users", "method": "POST", "module": "USER" },
      { "id": 2, "name": "UPDATE_USER", "apiPath": "/api/v1/users", "method": "PUT", "module": "USER" },
      { "id": 4, "name": "VIEW_USERS", "apiPath": "/api/v1/users", "method": "GET", "module": "USER" },
      { "id": 8, "name": "VIEW_COMPANIES", "apiPath": "/api/v1/companies", "method": "GET", "module": "COMPANY" }
    ],
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "Role created successfully"
}
```

**Errors:**
| Status | When |
|--------|------|
| 400 | Validation failed (blank name, `permissionIds` missing; an empty list is allowed) |
| 404 | One or more Permission IDs not found |
| 409 | Role name already exists |

---

### PUT /roles 🔒

**Request Body:**
```json
{
  "id": 3,
  "name": "HR",
  "description": "Updated description",
  "permissionIds": [1, 2, 4, 5, 8]
}
```

**Success Response (200):** same structure as POST.

**Note:** `permissionIds` replaces the entire permission list (not additive).

**Errors:**
| Status | When |
|--------|------|
| 400 | Validation failed |
| 404 | Role or Permission not found |
| 409 | Role name already used by another role |

---

### DELETE /roles/{id} 🔒

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": null,
  "message": "Role deleted successfully"
}
```

**Note:** Soft delete. The role disappears from lists and from users, but `user_role` / `permission_role` rows stay in the database.
JWTs already issued keep the role name until they expire.

**Errors:**
| Status | When |
|--------|------|
| 404 | Role not found |

---

## 5. Permissions

### GET /permissions 🔒

List all permissions with pagination.

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "meta": { "page": 1, "pageSize": 10, "pages": 1, "total": 10 },
    "result": [
      {
        "id": 1,
        "name": "CREATE_USER",
        "apiPath": "/api/v1/users",
        "method": "POST",
        "module": "USER",
        "createdAt": "20xx-01-01T00:00:00Z",
        "updatedAt": null
      }
    ]
  },
  "message": "Permissions retrieved successfully"
}
```

---

### GET /permissions/{id} 🔒

**Success Response (200):** single permission (same structure as list item above).

**Errors:**
| Status | When |
|--------|------|
| 404 | Permission not found |

---

### POST /permissions 🔒

**Request Body:**
```json
{
  "name": "CREATE_USER",
  "apiPath": "/api/v1/users",
  "method": "POST",
  "module": "USER"
}
```

**Success Response (201):**
```json
{
  "statusCode": 201,
  "data": {
    "id": 1,
    "name": "CREATE_USER",
    "apiPath": "/api/v1/users",
    "method": "POST",
    "module": "USER",
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "Permission created successfully"
}
```

**Errors:**
| Status | When |
|--------|------|
| 400 | Validation failed (blank `name`, `apiPath`, `method` or `module`; the `method` value is not checked against real HTTP methods) |
| 409 | Duplicate apiPath + method combination |

---

### PUT /permissions 🔒

**Request Body:**
```json
{
  "id": 1,
  "name": "CREATE_USER",
  "apiPath": "/api/v1/users",
  "method": "POST",
  "module": "USER"
}
```

**Success Response (200):** same structure as POST.

**Errors:**
| Status | When |
|--------|------|
| 400 | Validation failed |
| 404 | Permission not found |
| 409 | Duplicate apiPath + method (if changed to existing combo) |

---

### DELETE /permissions/{id} 🔒

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": null,
  "message": "Permission deleted successfully"
}
```

**Note:** Soft delete. The permission disappears from lists and from roles, but the join table rows stay.

**Errors:**
| Status | When |
|--------|------|
| 404 | Permission not found |

---

## 6. Dashboard

### GET /dashboard 🔓

Get summary counts for the admin dashboard.

> **Note:** this path is in the `SecurityConfig` WHITELIST (permitAll), so no token is needed. Confirm this is intended.

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "totalUsers": 50,
    "totalCompanies": 15,
    "totalRoles": 5,
    "totalPermissions": 20
  },
  "message": "Dashboard retrieved successfully"
}
```

---

## 7. Attendances

Daily attendance records. One record per user per day (`userId` + `workDate` is unique).
Times are local `HH:mm:ss`, dates are `yyyy-MM-dd`.

**Status rules:** the status is derived from `checkInTime`: none = `ABSENT`; after
`app.attendance.work-start-time` (default `09:00`) = `LATE`; otherwise `PRESENT`.
The only `status` value the server keeps from a request is `ON_LEAVE`. `PRESENT`, `LATE` and `ABSENT`
sent by the client are ignored and re-derived. Allowed values: `PRESENT`, `LATE`, `ABSENT`, `ON_LEAVE` (others: 400).

**Time rules:** `checkOutTime` needs a `checkInTime` and must not be before it (400 otherwise).

### GET /attendances 🔒

List attendance records with pagination (`page`, `size`, `sort`, same as `/users`).

**Success Response (200):** `data` is `{ meta, result[] }`, message "Attendances retrieved successfully". No filters yet.

---

### GET /attendances/{id} 🔒

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "id": 1,
    "userId": 4,
    "userName": "Normal User",
    "workDate": "2026-03-02",
    "checkInTime": "08:30:00",
    "checkOutTime": "17:30:00",
    "status": "PRESENT",
    "createdAt": "2026-03-02T10:00:00Z",
    "updatedAt": "2026-03-02T10:00:00Z"
  },
  "message": "Attendance retrieved successfully"
}
```

**Errors:** 404 Attendance not found.

---

### POST /attendances 🔒

**Request Body:**
```json
{
  "userId": 4,
  "workDate": "2026-03-02",
  "checkInTime": "08:30:00",
  "checkOutTime": "17:30:00",
  "status": null
}
```

**Success Response (201):** same structure as GET /{id}, message "Attendance created successfully".

**Errors:**
| Status | When |
|--------|------|
| 400 | Missing `userId` or `workDate`, or invalid time order |
| 404 | User not found |
| 409 | Record already exists for this user and date |

---

### PUT /attendances 🔒

**Request Body:**
```json
{
  "id": 1,
  "checkInTime": "10:00:00",
  "checkOutTime": "18:00:00",
  "status": null
}
```

**Success Response (200):** same structure as GET /{id}.

**Note:** `userId` and `workDate` cannot be changed. Status follows the rules above (derived unless `ON_LEAVE`).

**Errors:**
| Status | When |
|--------|------|
| 400 | Missing `id`, or invalid time order |
| 404 | Attendance not found |

---

### POST /attendances/check-in 🔑

Check in for today. **No JWT.** Authenticated with an API key in the `X-API-Key` header
(`app.attendance.api-key` in the app config; the repo defines no environment variable for it). The employee is identified by email.
Date and time come from the server clock. Status is derived (`PRESENT` or `LATE`).
If HR already created today's record without a check-in (for example `ABSENT`), it is filled in.

**Headers:** `X-API-Key: <key>`

**Request Body:**
```json
{ "email": "user@example.com" }
```

**Success Response (200):** same structure as GET /{id}, message "Checked in successfully".

**Errors:**
| Status | When |
|--------|------|
| 400 | Invalid or blank email, or today is marked `ON_LEAVE` |
| 401 | API key missing or wrong (also when no key is configured on the server) |
| 404 | No user with this email |
| 409 | Already checked in today |

---

### POST /attendances/check-out 🔑

Check out for today. Same headers and body as check-in. Sets `checkOutTime` on today's record.

**Success Response (200):** same structure as GET /{id}, message "Checked out successfully".

**Errors:**
| Status | When |
|--------|------|
| 400 | Invalid email, no check-in today ("No check-in found for today"), or already checked out |
| 401 | API key missing or wrong |
| 404 | No user with this email |

---

### DELETE /attendances/{id} 🔒

**Success Response (200):** `data` is null, message "Attendance deleted successfully".

**Errors:** 404 Attendance not found.

---

## 8. Files

### POST /files 🔒

Upload a single file to the server. The returned `fileName` is then used to update
`avatar` (user) or `logo` (company) via their respective PUT endpoints.

**Request:** `multipart/form-data`

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| file | file | yes | The file to upload |
| folder | string | yes | Target sub-folder: `avatars` or `logos` |

**Validation rules (rejected with 400 if violated):**

| Rule | Constraint |
|------|-----------|
| File name | Must not be blank. Characters other than letters, digits, `-` `_` `.` are replaced with `_` when stored |
| Allowed extensions | `jpg`, `jpeg`, `png`, `gif`, `webp` |
| Max file size | 5 MB (5,242,880 bytes) |
| Allowed folders | `avatars`, `logos` |

**Success Response (201):**
```json
{
  "statusCode": 201,
  "data": {
    "fileName": "1709123456789_avatar.jpg",
    "folder": "avatars",
    "fileUrl": "/uploads/avatars/1709123456789_avatar.jpg",
    "size": 204800,
    "uploadedAt": "20xx-02-28T10:00:00Z"
  },
  "message": "File uploaded"
}
```

**Errors:**
| Status | When |
|--------|------|
| 400 | No file provided |
| 400 | File name is blank |
| 400 | File extension not allowed (only jpg/jpeg/png/gif/webp) |
| 400 | File size exceeds 5 MB |
| 400 | Folder value is not `avatars` or `logos` |

Missing `file` or `folder` parameter has no dedicated handler, so the catch-all handler returns 500 (read from code, not run).

**Usage flow:**

```
1. POST /api/v1/files  →  { fileName: "1709123456789_avatar.jpg", ... }
2a. PUT /api/v1/users  →  { id: 1, ..., avatar: "1709123456789_avatar.jpg" }
2b. PUT /api/v1/companies  →  { id: 1, ..., logo: "1709123456789_logo.png" }
```

**File storage:**
- Files are saved under `{base-dir}/{folder}/` on the server file system
- `base-dir` is configured via `app.upload.base-dir` in `application.yml`
- Stored file name = `{epochMillis}_{sanitizedOriginalName}` to avoid collisions
- Served as static resources at `/uploads/**` (public, in the `SecurityConfig` WHITELIST)

---

> \* `/auth/me` and `/auth/logout` are in the `SecurityConfig` WHITELIST (permitAll) but still read the JWT / refresh cookie.
> Spring Security does not enforce a JWT on them, to be reviewed.

---

## 9. Holidays

Public holidays (one whole day each). Used by `WorkCalendar` to decide if a day is a working day
(a day is a working day when it is in `app.attendance.working-days` and is not a holiday).
Read: every role. Write: HR, SUPER_ADMIN.

### GET /holidays 🔒

**Query:** `year` (optional, 1 to 9999, else 400), `page`, `size`, `sort` (default sort: `holidayDate,asc`).

**Success Response (200):** `data` is `{ meta, result[] }`, message "Holidays retrieved successfully".

### GET /holidays/{id} 🔒

**Success Response (200):**
```json
{
  "statusCode": 200,
  "data": {
    "id": 1,
    "holidayDate": "2026-09-02",
    "name": "National Day",
    "createdAt": "2026-12-14T10:00:00Z",
    "updatedAt": "2026-12-14T10:00:00Z"
  },
  "message": "Holiday retrieved successfully"
}
```

**Errors:** 404 Holiday not found.

### POST /holidays 🔒

**Request Body:** `{ "holidayDate": "2026-09-02", "name": "National Day" }`

**Success Response (201):** same structure as GET /{id}, message "Holiday created successfully".

| Status | When |
|--------|------|
| 400 | Missing or invalid `holidayDate` (format `yyyy-MM-dd`), blank `name`, name over 255 characters |
| 409 | A holiday already exists on this date |

### PUT /holidays 🔒

**Request Body:** `{ "id": 1, "holidayDate": "2026-09-02", "name": "National Day" }`

**Success Response (200):** same structure as GET /{id}.

| Status | When |
|--------|------|
| 400 | Missing `id`, missing date, blank name |
| 404 | Holiday not found |
| 409 | The date belongs to another holiday |

### DELETE /holidays/{id} 🔒

Soft delete. **Errors:** 404 Holiday not found.

---

## 10. Statistics

### GET /statistics/attendance/me 🔒
### GET /statistics/attendance/users/{userId} 🔒

Monthly attendance numbers, summed from the daily summaries. `/me` reads the user id from the JWT (a `userId` sent by the
client is ignored). `/users/{userId}`: MANAGER, HR, SUPER_ADMIN. Units are working **hours**.

**Query:** `month` (`yyyy-MM`, optional, default is the current month).

**Success Response (200):** message "Statistics retrieved successfully".
```json
{ "statusCode": 200, "data": {
    "userId": 4, "month": "2026-12", "year": 2026, "asOfDate": "2026-12-13",
    "workedHours": 164.0, "overtimeHours": 6.5, "paidLeaveHours": 16.0, "unpaidLeaveHours": 8.0,
    "remainingLeaveHours": 80.0, "leaveRequestCount": 2,
    "lateCount": 3, "earlyLeaveCount": 1, "incompleteDays": 1 },
  "message": "Statistics retrieved successfully" }
```
- `asOfDate`: newest day of that month that has a summary (`null` when the month has none, the numbers are then 0).
  Today has no summary until the end-of-day job runs.
- `remainingLeaveHours` is the leave balance of the **year** of `month` (see section 11), not of the month. It is 96 for a user
  without a ledger line (default `app.leave.annual-hours`).
- `paidLeaveHours` and `unpaidLeaveHours` come from approved leave requests (section 12) plus missing hours no request covers.
- `leaveRequestCount` is the number of `APPROVED` leave requests **created** in that month (not the month of the leave).
- `overtimeHours` is the sum of the hours of `APPROVED` overtime requests (section 13) with a `workDate` in that month.

| Status | When |
|--------|------|
| 400 | `month` is not `yyyy-MM` |
| 401 / 403 | No token / no permission |
| 404 | `/users/{userId}`: user not found |

### POST /statistics/attendance/recompute 🔒

Recomputes the daily summaries (the numbers the end-of-day job writes) for past days. Use it after fixing data
by hand. HR and SUPER_ADMIN only. Re-running gives the same result.

**Request Body:**
```json
{ "userId": 4, "from": "2026-12-01", "to": "2026-12-14" }
```
`userId` is optional: when missing, every user is recomputed.

**Success Response (200):** message "Statistics recomputed successfully".
```json
{ "statusCode": 200, "data": { "processedUsers": 1, "failedUsers": 0, "summaries": 14 }, "message": "Statistics recomputed successfully" }
```
`failedUsers` counts users that were logged and skipped. A user gets no summary for days before the account was created.

| Status | When |
|--------|------|
| 400 | Missing `from` or `to`, wrong date format, `from` after `to`, `to` is today or in the future, range longer than 366 days |
| 404 | `userId` not found |

**Rules used for each working day** (hours, see ADR-005): worked time counts only inside the shift (default 09:00 to 18:00) minus the break
(12:00 to 13:00); every missing hour without a leave request is counted as unpaid leave; weekends and holidays are all zero.
Late = check-in after the shift start. Early leave = check-out before the shift end. Incomplete = only one of check-in / check-out.

**End-of-day job:** besides this endpoint, a job runs at `app.attendance.summary-cron` (default 23:55) and fills every day after
the newest summary up to today. Overtime and paid leave stay 0 until later phases.

---

## 11. Leave Entitlements

Annual leave ledger (ADR-005 phase 4). Lines are only added, never edited or deleted. All values are working **hours**.
Balance of a year = granted + adjusted - used. `granted` is the sum of the GRANT lines, or `app.leave.annual-hours` (default 96)
when the year has none. `used` is the paid leave already taken (approved PAID leave requests, see section 12).
Unused leave is **not** carried to the next year.

### POST /leave-entitlements 🔒

HR and SUPER_ADMIN only. After saving, the user's daily summaries of that year are recomputed up to yesterday.

**Request Body:**
```json
{ "userId": 4, "year": 2026, "kind": "ADJUST", "hours": -8, "note": "Corrected after a paper form" }
```
| Field | Rule |
|-------|------|
| `userId` | Required |
| `year` | Required, 2000 to 2100 |
| `kind` | Required: `GRANT` or `ADJUST` |
| `hours` | Required, -1000 to 1000. `GRANT` must be greater than 0. `ADJUST` must not be 0 (can be negative) |
| `note` | Max 255 characters. **Required for `ADJUST`** |

**Success Response (201):** message "Leave entitlement created successfully".
```json
{ "statusCode": 201, "data": { "id": 1, "userId": 4, "year": 2026, "kind": "ADJUST", "hours": -8.0,
    "note": "Corrected after a paper form", "createdAt": "2026-12-14T07:00:00Z", "createdBy": 1 },
  "message": "Leave entitlement created successfully" }
```

| Status | When |
|--------|------|
| 400 | Missing field, unknown `kind`, `year` or `hours` out of range, `GRANT` not positive, `ADJUST` zero or without a note |
| 401 / 403 | No token / no permission |
| 404 | User not found |

### GET /leave-entitlements/users/{userId} 🔒

Ledger of one user. HR, MANAGER and SUPER_ADMIN.

**Query:** `year` (optional, 2000 to 2100, default current year, else 400).

**Success Response (200):** message "Leave ledger retrieved successfully".
```json
{ "statusCode": 200, "data": {
    "userId": 4, "year": 2026, "grantedHours": 96.0, "adjustedHours": -8.0, "usedHours": 0.0,
    "remainingHours": 88.0, "defaultGrantApplied": true,
    "entries": [ { "id": 1, "userId": 4, "year": 2026, "kind": "ADJUST", "hours": -8.0,
                   "note": "Corrected after a paper form", "createdAt": "2026-12-14T07:00:00Z", "createdBy": 1 } ] },
  "message": "Leave ledger retrieved successfully" }
```
- `defaultGrantApplied` is `true` when the year has no GRANT line and the default annual hours were used.
- `remainingHours` can be negative when an ADJUST is too large. The API returns the negative number.

**Errors:** 400 bad `year`, 401 / 403, 404 user not found.

### GET /leave-entitlements/me 🔒

Same response, for the logged-in user. The id comes from the JWT, never from the client. All roles. Same `year` query and errors (no 404 case).

---

## 12. Leave Requests

ADR-005 phase 5. A request starts `PENDING`. Only `APPROVED` requests change the numbers. Units are working **hours**.
Past dates are allowed: approving a request for past days recomputes the daily summaries of those days.

| Field | Rule |
|-------|------|
| `type` | `PAID` (takes hours from the annual balance, hours above the balance become unpaid) or `UNPAID` |
| `durationType` | `FULL_DAY`, `HALF_DAY` or `RANGE` |
| `fromDate`, `toDate` | `toDate` is optional (default `fromDate`). `toDate` not before `fromDate`, at most 366 days |
| `halfDaySession` | `MORNING` or `AFTERNOON`. Required for `HALF_DAY`, which covers one day only |
| `fromTime`, `toTime` | `HH:mm`. Required for `RANGE`. Inside the shift, a multiple of `app.leave.hour-step` (0.5 hour), and `toTime` after `fromTime` on a one-day request |
| `reason` | Optional, max 500 characters |

- `FULL_DAY`: every working day from `fromDate` to `toDate` costs the standard hours (8). `HALF_DAY`: half of that.
- `RANGE`: from `fromDate` at `fromTime` to `toDate` at `toTime`. Example: 15/12 14:00 to 17/12 11:00 = 4 + 8 + 2 = 14 hours.
- Weekends and holidays inside a request cost nothing. A request with no working hours at all is a 400.
- Fields that do not belong to the `durationType` are ignored (saved as null).
- A request cannot overlap a `PENDING` or `APPROVED` request of the same user (409). A morning and an afternoon half day on the same day do not overlap.

**Who decides** (checked in the service, RBAC only checks the path):
- The request of an employee: HR, MANAGER or SUPER_ADMIN.
- The request of an HR, MANAGER or SUPER_ADMIN: SUPER_ADMIN only (another one, nobody decides their own request).
- Own request: 400. Not enough role: 403.

### POST /leave-requests 🔒

All roles. Creates a `PENDING` request for the caller (the user id comes from the JWT).

```json
{ "type": "PAID", "durationType": "RANGE", "fromDate": "2026-12-15", "fromTime": "14:00",
  "toDate": "2026-12-17", "toTime": "11:00", "reason": "Family trip" }
```

**Success Response (201):** message "Leave request created successfully", `Location: /api/v1/leave-requests/{id}`.
```json
{ "statusCode": 201, "data": { "id": 7, "userId": 4, "type": "PAID", "durationType": "RANGE",
    "fromDate": "2026-12-15", "toDate": "2026-12-17", "halfDaySession": null, "fromTime": "14:00:00", "toTime": "11:00:00",
    "status": "PENDING", "reason": "Family trip", "decidedBy": null, "decidedAt": null,
    "createdAt": "2026-12-14T07:00:00Z" },
  "message": "Leave request created successfully" }
```

| Status | When |
|--------|------|
| 400 | Missing `type` / `durationType` / `fromDate`, unknown enum value, `toDate` before `fromDate`, longer than 366 days, `HALF_DAY` without session or over several days, `RANGE` without times, time outside the shift or not a multiple of the step, no working hours |
| 401 / 403 | No token / no permission |
| 409 | Overlaps a `PENDING` or `APPROVED` request of the same user |

### GET /leave-requests/me 🔒

All roles. Requests of the caller, newest first. **Query:** `status`, `month` (`yyyy-MM`, requests that touch the month), `page`, `size`, `sort`.
Response: `data` is `{ meta, result[] }` like the other lists, `result` holds the objects above. 400 when `month` is not `yyyy-MM` or `status` is unknown.

### GET /leave-requests 🔒

HR, MANAGER, SUPER_ADMIN. Same response and query as `/me`, plus `userId` to filter one person.

### PUT /leave-requests/{id}/approve 🔒
### PUT /leave-requests/{id}/reject 🔒

HR, MANAGER, SUPER_ADMIN (and the "who decides" rule above). No body. Only a `PENDING` request.
`approve` sets `APPROVED`, `decidedBy`, `decidedAt`, then recomputes the past days of the request and every later day of the same year
(paid leave is spent in date order, so a later request can lose its balance). `reject` sets `REJECTED` and changes no number.

| Status | When |
|--------|------|
| 400 | The caller is the owner of the request |
| 401 / 403 | No token / no permission / role not enough for this request |
| 404 | Request not found |
| 409 | Request is not `PENDING` |

### PUT /leave-requests/{id}/cancel 🔒

All roles. The owner can cancel their own `PENDING` or `APPROVED` request. Someone else can cancel it only if they are allowed to decide it.
Cancelling an `APPROVED` request recomputes the past days like `approve`, and the balance is given back.
Errors: 401 / 403, 404, 409 (request is `REJECTED` or `CANCELLED`).

---

## 13. Overtime Requests

ADR-005 phase 6. A request starts `PENDING`. Only `APPROVED` requests change the numbers (`overtimeHours` of the day and of the month).
Units are working **hours**. Past days are allowed: approving a request for a past day recomputes the summary of that day.
Overtime never covers a missing hour of the same day (a late check-in stays unpaid).

| Field | Rule |
|-------|------|
| `workDate` | Required. Any day, also a day already past |
| `startTime`, `endTime` | `HH:mm`, required, same day. `endTime` after `startTime`, both a multiple of `app.leave.hour-step` (0.5 hour) |
| `reason` | Optional, max 500 characters |

- Working day: `startTime` must be at or after `app.attendance.work-end-time` (18:00).
- Weekend and holiday: any time of the day.
- A request cannot overlap a `PENDING` or `APPROVED` request of the same user on the same day (409). Touching ends (10:00 to 12:00 and 12:00 to 13:00) are fine.
- The response has `hours` = `endTime` minus `startTime` (not stored, worked out from the two times).
- **Who decides**: same rule as leave requests (section 12). Own request: 400. Not enough role: 403.

### POST /overtime-requests 🔒

All roles. Creates a `PENDING` request for the caller (the user id comes from the JWT).

```json
{ "workDate": "2026-12-14", "startTime": "18:00", "endTime": "20:30", "reason": "Release" }
```

**Success Response (201):** message "Overtime request created successfully", `Location: /api/v1/overtime-requests/{id}`.
```json
{ "statusCode": 201, "data": { "id": 3, "userId": 4, "workDate": "2026-12-14", "startTime": "18:00:00", "endTime": "20:30:00",
    "hours": 2.5, "status": "PENDING", "reason": "Release", "decidedBy": null, "decidedAt": null,
    "createdAt": "2026-12-14T07:00:00Z" },
  "message": "Overtime request created successfully" }
```

| Status | When |
|--------|------|
| 400 | Missing `workDate` / `startTime` / `endTime`, `endTime` not after `startTime`, time not a multiple of the step, start before the end of the shift on a working day |
| 401 / 403 | No token / no permission |
| 409 | Overlaps a `PENDING` or `APPROVED` request of the same user on that day |

### GET /overtime-requests/me 🔒

All roles. Requests of the caller, newest first. **Query:** `status`, `month` (`yyyy-MM`, by `workDate`), `page`, `size`, `sort`.
Response: `data` is `{ meta, result[] }` like the other lists. 400 when `month` is not `yyyy-MM` or `status` is unknown.

### GET /overtime-requests 🔒

HR, MANAGER, SUPER_ADMIN. Same response and query as `/me`, plus `userId` to filter one person.

### PUT /overtime-requests/{id}/approve 🔒
### PUT /overtime-requests/{id}/reject 🔒

HR, MANAGER, SUPER_ADMIN (and the "who decides" rule). No body. Only a `PENDING` request.
`approve` sets `APPROVED`, `decidedBy`, `decidedAt`, then recomputes the day of the request when it is before today (today is left to the end-of-day job).
`reject` sets `REJECTED` and changes no number.

| Status | When |
|--------|------|
| 400 | The caller is the owner of the request |
| 401 / 403 | No token / no permission / role not enough for this request |
| 404 | Request not found |
| 409 | Request is not `PENDING` |

### PUT /overtime-requests/{id}/cancel 🔒

All roles. The owner can cancel their own `PENDING` or `APPROVED` request. Someone else can cancel it only if they are allowed to decide it.
Cancelling an `APPROVED` request recomputes the day like `approve`.
Errors: 401 / 403, 404, 409 (request is `REJECTED` or `CANCELLED`).

---

## Error Response Format

All errors follow this structure:

```json
{
  "statusCode": 404,
  "message": "User not found with id: 99",
  "error": "Not Found"
}
```

Validation errors (400) list every failed field in `details`:

```json
{
  "statusCode": 400,
  "message": "Invalid data",
  "error": "Bad Request",
  "details": [
    "email: Email format is invalid",
    "name: Name must not be blank"
  ]
}
```

Other mapped errors: 409 `Resource already exists or is still referenced` (database unique key, including
values still held by soft deleted rows), 405 unsupported method, 400 unreadable body or bad parameter type,
500 `An internal error occurred, please try again later`.

---

## Endpoint Summary

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | /auth/login | 🔓 | Login |
| POST | /auth/register | 🔓 | Register |
| POST | /auth/refresh | 🔓 | Refresh token |
| POST | /auth/logout | 🔓* | Logout |
| GET | /auth/me | 🔓* | Current user info |
| GET | /users | 🔒 | List users |
| GET | /users/{id} | 🔒 | Get user |
| POST | /users | 🔒 | Create user |
| PUT | /users | 🔒 | Update user |
| DELETE | /users/{id} | 🔒 | Delete user |
| GET | /companies | 🔒 | List companies |
| GET | /companies/{id} | 🔒 | Get company |
| POST | /companies | 🔒 | Create company |
| PUT | /companies | 🔒 | Update company |
| DELETE | /companies/{id} | 🔒 | Delete company |
| GET | /roles | 🔒 | List roles |
| GET | /roles/{id} | 🔒 | Get role |
| POST | /roles | 🔒 | Create role |
| PUT | /roles | 🔒 | Update role |
| DELETE | /roles/{id} | 🔒 | Delete role |
| GET | /permissions | 🔒 | List permissions |
| GET | /permissions/{id} | 🔒 | Get permission |
| POST | /permissions | 🔒 | Create permission |
| PUT | /permissions | 🔒 | Update permission |
| DELETE | /permissions/{id} | 🔒 | Delete permission |
| GET | /dashboard | 🔓 | Dashboard summary counts |
| GET | /attendances | 🔒 | List attendances |
| GET | /attendances/{id} | 🔒 | Get attendance |
| POST | /attendances | 🔒 | Create attendance |
| POST | /attendances/check-in | 🔑 | Check in by email (API key) |
| POST | /attendances/check-out | 🔑 | Check out by email (API key) |
| PUT | /attendances | 🔒 | Update attendance |
| DELETE | /attendances/{id} | 🔒 | Delete attendance |
| POST | /files | 🔒 | Upload file (avatar / logo) |
| GET | /holidays | 🔒 | List holidays (filter `year`) |
| GET | /holidays/{id} | 🔒 | Get holiday |
| POST | /holidays | 🔒 | Create holiday |
| PUT | /holidays | 🔒 | Update holiday |
| DELETE | /holidays/{id} | 🔒 | Delete holiday |
| GET | /statistics/attendance/me | 🔒 | Monthly attendance statistics of the caller |
| GET | /statistics/attendance/users/{userId} | 🔒 | Monthly attendance statistics of a user |
| POST | /statistics/attendance/recompute | 🔒 | Recompute daily summaries for past days |
| POST | /leave-entitlements | 🔒 | Add a GRANT / ADJUST line to the leave ledger |
| GET | /leave-entitlements/users/{userId} | 🔒 | Leave ledger and balance of a user (filter `year`) |
| GET | /leave-entitlements/me | 🔒 | Leave ledger and balance of the caller (filter `year`) |
| POST | /leave-requests | 🔒 | Create a leave request (PENDING) |
| GET | /leave-requests/me | 🔒 | Leave requests of the caller (filters `status`, `month`) |
| GET | /leave-requests | 🔒 | All leave requests (filters `status`, `userId`, `month`) |
| PUT | /leave-requests/{id}/approve | 🔒 | Approve a PENDING request |
| PUT | /leave-requests/{id}/reject | 🔒 | Reject a PENDING request |
| PUT | /leave-requests/{id}/cancel | 🔒 | Cancel a PENDING or APPROVED request |
| POST | /overtime-requests | 🔒 | Create an overtime request (PENDING) |
| GET | /overtime-requests/me | 🔒 | Overtime requests of the caller (filters `status`, `month`) |
| GET | /overtime-requests | 🔒 | All overtime requests (filters `status`, `userId`, `month`) |
| PUT | /overtime-requests/{id}/approve | 🔒 | Approve a PENDING request |
| PUT | /overtime-requests/{id}/reject | 🔒 | Reject a PENDING request |
| PUT | /overtime-requests/{id}/cancel | 🔒 | Cancel a PENDING or APPROVED request |
