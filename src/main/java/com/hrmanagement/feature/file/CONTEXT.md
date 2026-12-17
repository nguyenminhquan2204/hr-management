# File — Implementation Context

## Purpose
Uploads one image to the local disk and returns its name and URL. The name is then saved on a user (`avatar`)
or company (`logo`) through their PUT endpoints. Decision: `docs/decisions/002-file-upload-strategy.md`.

## Key Files
| File | Role |
|------|------|
| `FileController.java` | `POST /api/v1/files` (`multipart/form-data`, params `file`, `folder`), returns 201 |
| `FileServiceImpl.java` | Validation, name sanitizing, write to disk |
| `dto/FileUploadResponse.java` | `fileName`, `folder`, `fileUrl`, `size`, `uploadedAt` |
| `config/properties/FileUploadProperties.java` | `app.upload.*`: `base-dir`, `max-file-size`, `allowed-extensions`, `allowed-folders` |
| `config/WebMvcConfig.java` | Serves `{base-dir}` at `/uploads/**` |

## Business Rules
- Errors carry message keys (`error.file.*`, ADR-006). A storage failure (IO) is logged and the client gets a generic key, so no server path is exposed.
- Checks in this order (all throw `FileUploadException`, 400): file present and not empty, name not blank,
  extension in `allowed-extensions` (case-insensitive), size not above `max-file-size` (5 MB), folder in `allowed-folders` (`avatars`, `logos`).
- Only the extension is checked (not the content type or the file bytes).
- Stored name = `{epochMillis}_{name}` where every character outside `A-Z a-z 0-9 . _ -` becomes `_`.
- Saved at `{base-dir}/{folder}/{storedName}`; URL is `/uploads/{folder}/{storedName}`.
- Nothing is stored in the database. Uploading does not link the file to any user or company.

## Security
- `POST /files` needs a JWT and the `UPLOAD_FILE` permission (SUPER_ADMIN, HR, USER roles by default).
- `/uploads/**` is in the SecurityConfig WHITELIST: anyone who knows the URL can read the file.

## Known Limits
- A missing `file` or `folder` parameter has no dedicated handler (probably 500, not verified).
- Replaced or orphaned files are never deleted from disk.
- Local disk only, no external storage.
