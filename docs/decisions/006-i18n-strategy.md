# ADR-006: Multi-language (i18n) for API messages

> Status: Implemented, phases 1 to 5 done (defaults chosen by the dev, 2026-12-17) | Branch: `feat/i18n`

## Context
- All API messages are English text written in code (about 129 exception messages, 66 validation messages, handler texts).
- The client needs Vietnamese messages too.

## Decision
- **Languages:** `en` (default) and `vi`. Add a new language by adding one `messages_xx.properties` file and the locale in `I18nConfig`.
- **How the language is chosen:** `Accept-Language` request header (`AcceptHeaderLocaleResolver`). Unknown or missing language falls back to `en`. No per-user setting for now.
- **Scope:** only API messages (errors, validation, success messages). DB data (role and permission names) and logs stay as they are.
- **Files:** `src/main/resources/messages.properties` (en) and `messages_vi.properties`, UTF-8.
- **Keys:** `error.<area>.<reason>`, `validation.<field>.<rule>`, `resource.<name>`, `field.<name>`, `success.<action>`.

## How messages are built
- Exceptions carry a key, not a sentence: `new InvalidRequestException(LocalizedMessage.of("error.leave.overlap", from, to))`.
  - `getMessage()` returns the key (use `getMessageKey()` in tests).
  - The old constructor `new XException("plain text")` still works (not translated). Use it only until the module is migrated.
- `ResourceNotFoundException` and `DuplicateResourceException` keep their call sites. The handler translates the resource and field names with `resource.<name>` and `field.<name>` keys (fallback: the raw name).
- `GlobalExceptionHandler` and the 401 / 403 handlers in `SecurityConfig` use the `Messages` helper.
- Validation: `message = "{validation.email.invalid}"` in DTOs. The MVC validator uses the same `MessageSource`.
- Arguments are passed as strings to avoid number formatting (`1000` becoming `1,000`).
- A missing key returns the key itself, so a gap is visible. `MessagesBundleTest` checks that `en` and `vi` have the same keys.

## Rules for new code
- No English sentence in `throw`, `@NotBlank(message = ...)` or `ApiResponse.*(...)`. Add a key to both files.
- Use `''` for an apostrophe in an `error.*` or `success.*` message with arguments (`MessageFormat` rule). Do NOT use an apostrophe in `validation.*` messages: Hibernate Validator fills `{min}` itself and does not read `''`.
- Success messages: `messages.get("success.<area>.<action>")` in the controller (inject `Messages`).

## Phases
| Phase | Work |
|---|---|
| 1 | Infrastructure: `I18nConfig`, `Messages`, CORS header, empty bundles |
| 2 | `GlobalExceptionHandler`, 401 / 403 handlers, shared exceptions |
| 3 | Migrate features: auth, user, company, role, permission, file |
| 4 | Migrate attendance, leave, holiday, statistic |
| 5 | Docs (`API_SPEC`, `ARCHITECTURE`, `PROJECT-RULES`, `CONTEXT.md`) |

## Not done (later)
- Success messages from `ApiResponse.success()` ("Success", "Created successfully").
- Per-user language (`users.locale`).
- Translating DB data.
