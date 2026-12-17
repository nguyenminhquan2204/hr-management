# Auth — Implementation Context
> Written: 2026-03-04 | Author: AI-assisted

## Business Context
Provides user registration, login, token refresh, logout, and "get current user"
endpoints. This is the security backbone of the HR Management System — every
protected API call depends on JWT tokens issued here.

## Technical Decisions
- **HS256 JWT via oauth2-resource-server**: leverages Spring Security's built-in
  JWT decoder/encoder infrastructure instead of a custom filter chain, reducing
  boilerplate and aligning with Spring Boot 4 conventions.
- **Refresh tokens stored as SHA-256 hashes**: raw JWT is never persisted; only
  its hex digest is stored. Prevents token exposure if the database is compromised.
- **Dual refresh-token delivery (cookie + body)**: the refresh token is returned
  both in an `HttpOnly; Secure; SameSite=Lax` cookie and in the JSON response
  body. Browser clients use the cookie automatically; mobile/API clients use the
  body. The `/refresh` endpoint checks cookie first, then falls back to body.
- **Token rotation on refresh**: old refresh token is revoked, new pair issued.
  Prevents replay attacks with stolen refresh tokens.
- **Multi-device support**: each login creates a separate `RefreshToken` row with
  `deviceInfo` and `ipAddress`, allowing a user to be logged in on multiple
  devices simultaneously.
- **No auto-login on register**: registration returns user data only; the client
  must call `/login` separately. Keeps concerns separated and allows future
  email-verification to slot in before first login.
- **Messages are translated** (ADR-006): English by default, Vietnamese with `Accept-Language: vi`.
  Success texts come from `Messages` in the controller, refresh token errors are `InvalidTokenException`
  with keys `error.auth.refreshToken.*`. Validation texts are keys in `LoginRequest` / `RegisterRequest`.

## Considered and Rejected
- **RS256 asymmetric keys**: rejected because the system is a single-service
  monolith — no need for public-key verification by third parties. HS256 is
  simpler to configure and sufficient for this architecture.
- **Storing raw refresh tokens**: rejected for security reasons — a DB leak would
  expose all active sessions. SHA-256 hashing adds negligible overhead.
- **Stateful sessions (HttpSession)**: rejected to keep the API fully stateless
  and horizontally scalable without sticky sessions.

## Dependencies
- Depends on: `feature/user` (User entity, UserRepository for credential lookup)
- Depends on: `security/CustomUserDetailsService` (loads UserDetails for AuthenticationManager)
- Depended by: every protected endpoint (they require a valid JWT issued here)

## Known Limitations
- No expired/revoked token cleanup job running: `ScheduledTasks.cleanupExpiredRefreshTokens`
  exists but `@Scheduled` is commented out, so old `RefreshToken` rows accumulate.
- `revokeAllByUserId` is used by `UserServiceImpl.delete` (revoke tokens of a deleted user).
  It is not exposed as a "logout from all devices" endpoint.
- `/auth/me` and `/auth/logout` are in the SecurityConfig WHITELIST (permitAll). `logout` reads only the
  cookie and returns 401 (cookie not cleared) when the cookie token is unknown.
- `AuthServiceImpl.login` / `register` / `getMe` use `userRepository`, so soft deleted users cannot log in.
- Password rule differs: register needs 8-100 chars, `POST /users` needs at least 6.
- Cookie `Max-Age` (3 days, hardcoded in `AuthController`) is shorter than the refresh token TTL
  (`jwt.refresh-expiration`, 7 days in the example config), so the cookie can expire while the
  token is still valid. Body-token clients get the full TTL. No code or ADR says if this is on purpose.
- No email verification on registration — users can register with any email.
  Acceptable for the current development phase.
- Access-token expiration in `application.yml` is set to ~1000 days
  (`86400000000` ms) — likely a configuration typo (intended 1 day =
  `86400000` ms). Should be corrected before production.
- The local `application-test.yml` (git-ignored) defines `jwt.expiration`, but `AuthServiceImpl` reads
  `jwt.access-token-expiration`. The example file `application-test.example.yaml` has the same key name.
  Context start in the `test` profile fails unless the property is added.

## Refactor Log
(Add entries here when significant changes are made. Do NOT edit sections above.)
