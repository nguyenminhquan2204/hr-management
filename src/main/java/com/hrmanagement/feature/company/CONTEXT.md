# Company — Implementation Context
> Written: 2026-03-01 | Author: @dev

## Business Context
Represents an employer organization in the HR system. A user (employee) can belong
to one company (`users.company_id` is nullable). This module provides
the full lifecycle management (create, read, update, soft delete) for company records.

## Technical Decisions
- **Unique constraint on `name` via `@Table(uniqueConstraints = ...)`**: Company names
  must be globally unique to avoid ambiguity when employees are assigned to a company.
  Used `@Table(uniqueConstraints)` (not `@Column(unique = true)`) to stay consistent
  with the `Permission` entity pattern already in the codebase.
- **`@Column(columnDefinition = "TEXT")` on `description`**: DATABASE.md specifies
  TEXT type. Without this annotation Hibernate defaults to VARCHAR(255), which would
  silently truncate long company descriptions.
- **`@Column(length = 500)` on `address` and `logo`**: Matches DATABASE.md VARCHAR(500)
  spec. A URL or full address can exceed the default 255 limit.
- **No `@OneToMany users` on the entity**: The `User → Company` FK lives on the User
  side. Adding the inverse collection now would pull in the User entity as a compile-time
  dependency, coupling two independent Phase 1 modules. The relationship will be added
  in Phase 3 when User is refactored.
- **Duplicate check before save (not after)**: `existsByName()` is called before
  `companyRepository.save()` to avoid relying on DB constraint violations, which are
  harder to translate into meaningful API error messages.
- **Soft delete in `delete()`**: loads the entity with `findById` and calls `softDelete()`
  (sets `deletedAt` / `deletedBy`). The row stays in the DB and `@SQLRestriction` hides it.
  Users of the company are kept and get `company_id = NULL` (`UserRepository.clearCompany`).
  The company `name` stays unique across deleted rows too.

## Considered and Rejected
- **`@Column(unique = true)` on `name`**: Functionally equivalent but inconsistent with
  `Permission.java` which uses `@Table(uniqueConstraints)`. Rejected for consistency.
- **`@NotBlank` on optional fields (`description`, `address`, `logo`)**: Rejected
  because these are genuinely optional — a company may not have a logo yet or a known
  address. `@NotBlank` would also reject `null`, breaking partial creates.
- **Returning raw entity from controller**: Rejected — controller always returns DTOs
  per PROJECT-RULES.md to keep API shape stable and decouple internal fields.

## Dependencies
- **Depends on**: no entity relation. `CompanyServiceImpl.delete` uses `UserRepository.clearCompany` (feature `user`), so `company` and `user` depend on each other.
- **Depended by**: `User` (`ManyToOne Company`), `DashboardServiceImpl` (count). `UserRepository.clearCompany` is called on delete.

## Known Limitations
- ⚠️ **No `List<User> users` on `Company`**: the inverse side of `User → Company` is not mapped.
- ⚠️ **No search / filter on `getAll`**: paginated list only (`page`, `size`, `sort`), no name filter.
- ⚠️ **`logo` field stores a path/URL string only**: File upload (actual binary) is a
  separate concern handled by the File Upload feature (Phase 6, ADR-002). This field
  just stores the resulting path returned by the upload endpoint.

## Refactor Log
(No changes yet — add entries here when the module is modified.)

- **Messages (ADR-006)**: errors use `LocalizedMessage` keys, success and validation texts are keys too. Add new texts to `messages.properties` and `messages_vi.properties` (PROJECT-RULES section 19).
