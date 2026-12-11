Sync the project docs with the real code. The code is the source of truth. Do not trust the docs, do not trust `PROJECT-STATUS.md`, and do not guess from branch names or commit titles.

Optional argument: `$ARGUMENTS` (a doc name such as `database`, `api`, `architecture`, `status`, `context`, or empty = all docs).

## Step 0: Read the rules first
1. Read `docs/PROJECT-RULES.md` (conventions, doc style).
2. Read every doc you are about to change, fully, before you edit it.
3. Run `git status --short`, `git log --oneline -15` and `git diff main --stat` to see what changed recently. Use this only to know where to look. Always confirm in the code.

## Step 1: Collect facts from code (read-only)
Collect these facts with the Read, Grep and Glob tools. Do not run the app or the tests unless a step says so.

| Fact | Where to look |
|------|---------------|
| Features and packages | `src/main/java/**/feature/*/` (each folder = one feature) |
| Endpoints | `@RequestMapping`, `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping` in `*Controller.java` |
| Request params, filters, body fields, validation | controller method args, `dto/*.java` (records, `@NotBlank`, `@Size`, ...) |
| Response shape and status codes | controller return types, `ApiResponse`, `GlobalExceptionHandler`, exceptions thrown in `*ServiceImpl` |
| Entities, columns, lengths, nullability | `@Entity` classes: `@Table`, `@Column`, `@Enumerated`, `@UniqueConstraint`, `@Index`, `BaseEntity` |
| Relations | `@ManyToOne`, `@OneToMany`, `@ManyToMany`, `@JoinColumn`, `@JoinTable`, `fetch` |
| Soft delete and audit | `BaseEntity`, `@SQLDelete`, `@SQLRestriction`, `JpaAuditingConfig` |
| Security: public paths, filters, JWT algorithm | `SecurityConfig` (WHITELIST, filters), `JwtConfig`, `security/*` |
| Permissions and role grants | `PermissionCatalog`, `DatabaseSeeder`, `PermissionSynchronizer` |
| Config keys and defaults | `application.example.yml`, `*Properties.java` |
| Scheduled jobs | `@Scheduled`, `@EnableScheduling` (check if the annotation is active or commented out) |
| Enums | `util/constant/*Enum.java` |
| Tests | `src/test/java/**` (list the classes per feature, count `@Test` methods) |
| Dependencies and versions | `pom.xml` |
| Decisions | `docs/decisions/*.md` (do not edit old ADRs, only link them) |

Rules for collecting:
- Open the real file. Never answer from memory or from an old doc.
- For every claim you plan to write, you must have read the line of code that proves it.
- If two places disagree (doc vs code, or code vs code), the code wins. Write the conflict in the report.
- Do not copy secrets (JWT secret, API key, DB password) into any doc. Use `edit this`, `<key>` or env variable names.

## Step 2: Update each doc

Edit only the parts that are wrong or missing. Keep the existing style, headings and language of each file. Do not rewrite a section that is already correct.

### `docs/DATABASE.md`
- ERD diagram contains every table and every relation (including join tables).
- One table section per entity: column, type, constraints, description. Use real types: no `length` means VARCHAR(255). No `nullable = false` means NULLABLE.
- Unique constraints and indexes: list only what the entity declares.
- Shared audit columns: describe once in "Audit Columns". Do not repeat them per table.
- Relationships Summary, JPA mapping snippets and "Migration Notes" (table count, ddl-auto) match the code.
- Sample data matches `PermissionCatalog` and `DatabaseSeeder` (roles, permission count, role grants).

### `docs/API_SPEC.md`
- Every controller endpoint has a section. Remove endpoints that no longer exist.
- Per endpoint: method, path, auth mark (🔓 public, 🔒 JWT, 🔑 API key), query params, body fields, success response, error table (status + when).
- Auth mark must match `SecurityConfig`. If a path is in the WHITELIST, it is 🔓 even if the controller reads the JWT. Add a note when that looks wrong.
- Section numbers are in order. "Endpoint Summary" table matches the sections one to one.
- Base URL port matches `server.port` in the config.

### `docs/ARCHITECTURE.md`
- Feature package tree and feature dependency graph match the folders in `feature/`.
- Auth, refresh and permission check flows match the code (JWT algorithm, token lifetimes source, cookie flags, filters, authorization manager).
- Cross-cutting concerns (audit, soft delete, exception handling, DTO rules) match the code.
- "Future Considerations" must not list something that is already built.

### Feature `CONTEXT.md` files (`src/main/java/**/feature/*/CONTEXT.md`)
- For each feature whose files changed, update: key files, business rules, relations, endpoints, dependencies, known limits.
- If a feature has no `CONTEXT.md` yet and has a service with business rules, create one in the same format as the others.

### `docs/PROJECT-STATUS.md` (do this last)
Follow the rules of `.claude/commands/update-status.md`, with these changes:
- Base "Completed", milestones and "Next Tasks" on what you verified in code in this run, not on the old file.
- Tick a milestone only if the code and its tests exist. Use `[~]` for partly done.
- Put every mismatch you found into "Deferred Issues" with a priority:
  - [P1] security problem or data loss risk (for example a public endpoint that should be protected)
  - [P2] wrong behavior, dead code, missing job, doc vs code conflict that needs a decision
  - [P3] cleanup or nice to have
- Do not write the goal of a branch or an "In Progress" item unless a commit, a changed file or the user said so.
- Keep the file under 80 lines. Move old "Completed" items to `docs/PROJECT-STATUS-ARCHIVE.md`.
- Header: today's date, keep the author, session number + 1.

### Other docs
- `docs/PROJECT-RULES.md` and `docs/decisions/*`: do not edit. If code breaks a rule or an ADR, report it. Do not change the rule to fit the code.

## Step 3: Check your own work
Before the final answer:
1. Re-grep: every endpoint path in `API_SPEC.md` exists in a controller, and every controller endpoint is in `API_SPEC.md`.
2. Every table in `DATABASE.md` has an `@Table` entity, and every `@Table` is in the doc.
3. Every `feature/*` folder appears in `ARCHITECTURE.md`.
4. `PROJECT-STATUS.md` is under 80 lines and has no stale item (for example "next task" that is already done).
5. No secret, no real email or password was copied into a doc.

## Step 4: Report
Reply in the language the user wrote in. Keep it short. Use this format:

**Updated:** one bullet per file with the main changes.
**Code vs doc conflicts:** table with columns `Topic | Doc said | Code does | Action taken`.
**Needs your decision:** questions only the user can answer (for example "is this endpoint public on purpose?"). Docs describe the current code until the user decides.
**Not verified:** anything you could not prove from code (for example behavior that needs MySQL or a running app).

## Do not
- Do not change source code, tests, `pom.xml` or config files. Docs only.
- Do not invent endpoints, columns, features or dates.
- Do not delete content that is still true.
- Do not use the em dash character. Use commas, colons or parentheses.
- Do not commit or push. Leave changes in the working tree for the user to review.
