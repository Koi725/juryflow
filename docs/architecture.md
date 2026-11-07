# Architecture

## Overview

```
Electron app (Windows)                              Docker Compose
  Next.js static export  ── HTTPS/JSON ─►  nginx (production) ─► server (Spring Boot, :8080) ──► PostgreSQL
  (or a browser tab)                       (development: direct)
```

- The client is a static Next.js export, shown in a browser tab or inside Electron. It talks to the server only through the JSON API described in `docs/api.md`.
- The server owns all rules and all authorization. The client never decides who may do what; it only hides what a role may not do.
- PostgreSQL is the only state. The schema is managed by Flyway. Uploaded deliverables are stored by the server.
- `GET /api/health` (no token) reports whether the database answers; Docker healthchecks, nginx and the client's connection indicator use it.

## Client layers

```
Screen component ──► service interface ──► mock implementation (data/ records, in memory)
                                      └──► HTTP implementation ──► http-client ──► Spring Boot API
```

- Components never read mock data directly and never call `fetch`; `services/index.ts` is the single switch between mock and HTTP, driven by `DATA_SOURCE` (`mock` | `api`) from the runtime config.
- In `api` mode **every** service is HTTP (`createHttpServices`): auth, users and professors, students, editions, projects, deliverables, defences, grading and minutes. There are no mock fallbacks. Mock mode stays for tests and offline demos, and the mocks follow `docs/api.md` (shapes, error codes, deviations) so both modes behave alike.
- Differences between the data sources are `capabilities` on the services (`.xlsx`-only import against the API, `.csv` too in the mock).
- **Connection status**: in `api` mode the app shell polls `GET /api/health` (every 30 s while up, exponential back-off to 2 minutes while down) and shows "Server connected" or "Server unreachable - retrying" in the top bar. The mock never shows it.
- **Criteria lock**: the criteria list carries `locked`; the editor is read-only when it is true and `409 CRITERIA_LOCKED` has a friendly message.
- **Edition comparison**: `GET /api/courses/{courseId}/editions/comparison` (any professor) feeds a screen with a course picker (courses come from `/api/editions/mine`, because the course list is admin-only), a table of editions side by side and two bar charts (final grade distribution, projects by state) drawn with SVG.
- **Administration screens**: professors (list, create, grant or revoke admin; an admin cannot revoke their own rights), login activity (`GET /api/admin/audit/logins`, paged), edition edit and delete (a delete is confirmed in the page; `409 EDITION_NOT_EMPTY` is explained), and supervisor reassignment on the project page (`PUT /api/projects/{id}/supervisor`, only until the defence is scheduled, written to the history as "Supervisor reassigned"). Administrators reach any project from a "Projects in progress" card on the professor dashboard.
- **Student grade**: the project page shows `GET /api/projects/{id}/my-grade` once the project is `CLOSED`, and a note before that (`409 GRADE_NOT_AVAILABLE`).
- The server's `code` on every error is kept on `ServiceError`; the client maps codes to friendly messages (`data/common/error-content.ts`), shows `fieldErrors` inline, treats `403 PASSWORD_CHANGE_REQUIRED` as "go to the password screen" and reads `Retry-After` on `429`.
- Files: deliverables go up as multipart; deliverables and `minutes.pdf` come down through `http-client.download` and `lib/save-file.ts` (browser download, or the desktop app's Save As dialog through the preload bridge).
- `services/common/http-client.ts` is the only code that calls `fetch`: base URL from the runtime config, bearer token (kept in memory only), JSON and multipart bodies, timeout. API errors (`ApiError`) become the same `ServiceError` subclasses the mock throws; `401` on an authenticated call clears the session and the app shows the sign-in screen.
- Services mirror the backend: Promises, `ServiceError` subclasses for 400/401/403/404/409, authorization checks, the project state machine and the grade formula. Types for auth, user, edition, student, import and criteria match the backend DTOs.
- The client is a static export, so screens read their parameters from the query string.

## Desktop shell

```
Electron main process ── app://juryflow ──► client static export (resources/client)
        │   preload: window.juryflow = { appVersion, config, saveFile }
        └── CSP: 'self' + the API origin ──► HTTPS ──► Spring Boot API (CORS must allow app://juryflow)
```

- The window loads the export through the custom protocol `app://juryflow`, registered as a standard, secure scheme. The origin of the app is therefore exactly `app://juryflow`; the **server must allow that origin with CORS** (the browser sends a preflight for JSON and `Authorization`).
- Secure defaults: context isolation, no Node integration, sandbox, strict CSP built per launch from the configured API URL (inline scripts of the export are allowed by hash), no remote content, external links open in the system browser, a minimal preload (read-only config, and a `saveFile` that opens the native Save As dialog).
- Runtime config is a JSON file next to the executable, in the user data folder or named by `JURYFLOW_CONFIG`; the preload hands it to the page. One build can therefore point to local, staging or production servers. In development the client dev server proxies `/api` instead, so no CORS is needed.
- Packaging: `electron-builder`, Windows x64 NSIS installer; CI builds it on `windows-latest`, installs it silently, launches it with a debugging port, attaches Playwright over CDP to check that `app://juryflow` rendered the login screen, and uninstalls it (`desktop/scripts/installed-smoke.mjs`).

## Server layers

Each feature package contains its own layers:

```
Controller  ── HTTP, validation (@Valid), maps DTOs
   │
Service     ── use cases, authorization (AccessGuard), transactions
   │
Entity / Repository ── domain behaviour, persistence (Spring Data JPA)
```

- Controllers never touch repositories or entities.
- DTOs are records at the boundary; entities are never serialized.
- `common/` holds cross-cutting code: configuration, security wiring, error handling, base classes.

## Authentication flow

Opaque bearer tokens, no sessions.

1. **Login** - `POST /api/auth/login` with username and password. The service loads the active user and checks the BCrypt hash. Unknown user, wrong password and inactive user all return the same `401` message.
2. **Token issue** - 32 random bytes (`SecureRandom`), Base64url encoded, returned once to the client. Only the SHA-256 hash is stored in `auth_tokens`, with `user_id`, `expires_at` and `revoked`. Lifetime is `TOKEN_TTL` (default 8h).
3. **Request** - the client sends `Authorization: Bearer <token>`. `BearerTokenFilter` hashes the value and asks `AuthService.authenticate`, which accepts the token only if it exists, is not revoked, is not expired and its user is active. The result (`AuthenticatedUser`: id, username, role, admin flag, token id) is put in the security context.
4. **Authorization** - the filter chain requires authentication for everything except login. Role and admin checks happen in services through `AccessGuard`.
5. **Logout** - `POST /api/auth/logout` marks the caller's token as revoked.

Unauthenticated requests get `401`, forbidden ones `403`, both with the standard JSON error body.

## Error format

```json
{
  "timestamp": "2026-03-01T09:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/auth/login",
  "fieldErrors": [{ "field": "username", "message": "must not be blank" }]
}
```

Unexpected errors return a generic `500` message; details go to the server log only.

## Bootstrap

On startup, if there are no users and `ADMIN_USERNAME` / `ADMIN_PASSWORD` are set, an admin professor is created. Otherwise nothing happens.

## Deployment (dev)

`docker-compose.yml` runs PostgreSQL (named volume, healthcheck) and the server (multi-stage image, non-root user) which starts only when the database is healthy.
