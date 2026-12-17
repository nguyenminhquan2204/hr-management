# Permission — Implementation Context
> Written: 2026-03-01 | Author: @dev

## Business Context
Permission is the lowest-level building block of the RBAC system. It maps a specific HTTP
method + API path combination to a named action (e.g., `POST /api/v1/users` → `CREATE_USER`).
Roles aggregate permissions; users are assigned roles — so nothing else in the auth system
can work until this module exists.

## Technical Decisions
- **Java records for DTOs**: Request records use Jakarta validation on components; response record
  uses `static fromEntity()` factory. All feature DTOs are records now.
- **`(api_path, method)` as unique key**: Two permissions with the same path and method would
  be ambiguous at authorization time. Enforced at DB level (`@UniqueConstraint`) and at service
  level (`existsByApiPathAndMethod` before save).
- **`method` stored as plain String**: Kept flexible (no enum) so the RBAC middleware in Phase 7
  can match incoming `HttpServletRequest.getMethod()` directly without conversion.
- **Audit and soft delete via `BaseEntity`**: timestamps and `*_by` columns are filled by Spring Data
  auditing (an older version used `@PrePersist` / `@PreUpdate`). `delete()` is a soft delete, and the
  `(api_path, method)` unique key still counts deleted rows (re-creating it returns 409).
- **Default permissions live in `config/seed/PermissionCatalog`** (26 entries). `DatabaseSeeder` and
  `PermissionSynchronizer` read it. Permissions created through this API do not reload the RBAC cache
  (`PermissionAuthorizationManager.loadCache()` runs only at startup and in the synchronizer).
- **PUT without path variable** (`PUT /api/v1/permissions`): The `id` is in the request body
  per API_SPEC.md convention — keeps update payload self-contained and consistent with role/user
  update endpoints.

## Considered and Rejected
- **Enum for `method` field**: Rejected — would require conversion from `HttpServletRequest`
  method string at RBAC check time; plain String is simpler and equally safe with DB constraint.
- **`@CreationTimestamp` / `@UpdateTimestamp`**: Rejected. Timestamps now come from `BaseEntity`
  (`@CreatedDate` / `@LastModifiedDate`, Spring Data auditing), not `@PrePersist` / `@PreUpdate`.

## Dependencies
- Depends on: nothing (fully independent — lowest node in the dependency graph)
- Depended by: `role` (ManyToMany via `permission_role` join table — Phase 2), `dashboard` (count),
  `security/PermissionAuthorizationManager` (reads role permissions)

## Known Limitations
- ⚠️ No `module` value validation — accepted string like `"INVALID_MODULE"` will persist silently.
  Intentional: module is a UI/grouping hint only; strict validation can be added in Phase 7 if needed.
- ⚠️ `GET /api/v1/permissions` has no default sort. Clients can pass `sort=field,asc`.
- ⚠️ Integration tests require a running MySQL instance, the database set in `application-test.yml` (profile `test`, local `hr_management_test`).
  This is by design (PROJECT-RULES.md bans H2). CI must provision a MySQL container.

## Refactor Log
_No changes yet._

- **Messages (ADR-006)**: errors use `LocalizedMessage` keys, success and validation texts are keys too. Add new texts to `messages.properties` and `messages_vi.properties` (PROJECT-RULES section 19).
