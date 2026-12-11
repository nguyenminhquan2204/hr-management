# Project Status Archive

Completed items moved out of `PROJECT-STATUS.md` to keep it under 80 lines.

## Completed (Phase 0 to Phase 3, up to 2026-03-02)
- ✅ Project skeleton (Spring Boot 4, Maven, application.yml)
- ✅ Documentation setup (CLAUDE.md, PROJECT-RULES, ARCHITECTURE, DATABASE, API_SPEC)
- ✅ ADR-001: Refresh token strategy decided (Cookie + Body)
- ✅ ADR-002: File upload strategy decided (Local Storage + Static Resource Serving)
- ✅ AI workflow setup (.claude/commands/)
- ✅ Base exception classes (ResourceNotFoundException, DuplicateResourceException)
- ✅ GlobalExceptionHandler (@RestControllerAdvice)
- ✅ ApiResponse wrapper (class with factory methods)
- ✅ SecurityConfig (permitAll on `/`, `/auth/**`; JWT enforced on rest)
- ✅ JwtConfig (JwtEncoder, JwtDecoder, ready, enforced)
- ✅ Auth login endpoint (JWT token generation)
- ✅ **[2026-03-01]** Permission CRUD, 11 unit tests, 11 integration tests, CONTEXT.md
- ✅ **[2026-03-01]** Company CRUD, 11 unit tests, 13 integration tests
- ✅ **[2026-03-02]** Role CRUD (ManyToMany Permission), 14 unit tests, 13 integration tests, CONTEXT.md
- ✅ **[2026-03-02]** User CRUD refactor (ManyToOne Company, ManyToMany Role, DTOs, pagination), 13 unit tests, 16 integration tests, CONTEXT.md
