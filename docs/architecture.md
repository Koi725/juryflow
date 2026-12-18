# Architecture

## Overview

```
JavaFX client (Windows, jpackage image)                      Server
  remote mode: ApiClient ── HTTPS/JSON ─► nginx (production) ─► Spring Boot (:8080) ──► PostgreSQL
  local mode:  ApiClient ── HTTP/JSON ──► 127.0.0.1:<port>  ─► bundled server jar    ──► PostgreSQL
               (the client starts and stops the jar as a child process)
```

- The client is a JavaFX 21 desktop application (`client-fx/`). It talks to the server only through the JSON API described in `docs/api.md`.
- The server owns all rules and all authorization. The client never decides who may do what; it only hides what a role may not do.
- PostgreSQL is the only state. The schema is managed by Flyway. Uploaded deliverables are stored by the server.
- `GET /api/health` (no token) reports whether the database answers; Docker healthchecks, nginx, the local-mode launcher and the client's connection indicator use it.

## Client layers (JavaFX)

```
FXML view ── Controller (thin) ──► Service (blocking, one method per endpoint) ──► ApiClient ──► Spring Boot API
                  │                                                                    (the only HTTP code)
                  └── BaseController.run(...): worker thread, result back on the FX thread
```

- Package by feature (`auth`, `project`, `deliverable`, `defence`, `grading`, `minutes`, `comparison`, `admin`, `common`). Each feature has `model/` with its DTO records (mirroring the server DTOs) and its `*Service`; controllers load an FXML from `resources/fxml/<feature>/`. `common/AppServices` builds every service on one `ApiClient` and is the registry controllers use.
- Controllers never build URLs and never call `ApiClient`; services never touch the UI. Service calls block, so a controller runs them with `BaseController.run`, which keeps the FX thread free.
- `ApiClient` is the single HTTP class (`java.net.http`): base URL, bearer token (kept in memory only), JSON and multipart bodies, downloads with the file name from `Content-Disposition`, timeouts. API errors become an `ApiException` that keeps the server's `code`, `fieldErrors` and, for `429`, the `Retry-After` seconds. A `401` on an authenticated call clears the token and notifies a listener (the shell returns to sign-in); `403 PASSWORD_CHANGE_REQUIRED` notifies another (the shell opens the password screen).
- One stylesheet (`theme.css`), no inline styles; user-facing messages for error codes and statuses come from the `text/` resources.
- **Connection status**: the shell polls `GET /api/health` and shows "Server connected" or "Server unreachable - retrying".
- **Criteria lock**: the criteria list carries `locked`; the editor is read-only when it is true and `409 CRITERIA_LOCKED` has a friendly message.
- **Edition comparison**: `GET /api/courses/{courseId}/editions/comparison` (any professor) feeds a screen with a course picker (courses come from `/api/editions/mine`, because the course list is admin-only), a table of editions side by side and two charts (final grade distribution, projects by state).
- **Administration screens**: professors (list, create, grant or revoke admin; an admin cannot revoke their own rights), login activity (`GET /api/admin/audit/logins`, paged), edition edit and delete (confirmed; `409 EDITION_NOT_EMPTY` is explained), supervisor reassignment on the project page (`PUT /api/projects/{id}/supervisor`, only until the defence is scheduled).
- **Student grade**: the project page shows `GET /api/projects/{id}/my-grade` once the project is `CLOSED`, and a note before that (`409 GRADE_NOT_AVAILABLE`).
- Files: deliverables go up as multipart; deliverables and `minutes.pdf` come down as `DownloadedFile` and are saved through a native `FileChooser`.

## Run modes and the standalone Windows app

```
juryflow.properties ──► ConfigLoader ──► AppConfig(mode = LOCAL | REMOTE)
                                            │
      REMOTE: base URL = server.url         │        LOCAL: StartupCoordinator ──► LocalServer
                                            │              java -jar server.jar (child process, 127.0.0.1:<port>,
                                            ▼                      env: DB_URL, DB_USER, DB_PASSWORD, profile, admin bootstrap)
                                       ApiClient          waits for GET /api/health = UP, appends its output to a log file,
                                                          destroys the process tree when the app exits
```

- **Configuration** is `juryflow.properties` (keys documented in `client-fx/packaging/juryflow.properties`), the first existing of: `--config=<path>`, `JURYFLOW_CONFIG`, in the installation folder, `%APPDATA%\JuryFlow\` (`~/.juryflow/` on other systems), built-in defaults (remote, `http://localhost:8080`).
- **Local mode** is what the Windows installer sets up: the jpackage image contains the client, a Java runtime and the server jar. The launcher starts the jar with the bundled runtime, binds it to `127.0.0.1` only, passes the database settings and the admin bootstrap through environment variables, and waits for the health endpoint. If a server already answers on the port, it is used and left running. If the process dies or does not answer in time, the user gets the reason (recognised PostgreSQL problems: not reachable, wrong password, missing database, port in use), the log file path and the last log lines. PostgreSQL is not bundled: it must be reachable at `local.db.url`. The installer does not provision it; it is a documented prerequisite ([deployment.md](deployment.md), "Without Docker"). The server log goes to `%APPDATA%\JuryFlow\logs\server.log`.
- **Remote mode** uses `server.url`; nothing runs locally. CORS does not apply to the JavaFX client (it is not a browser); the server setting stays for other web clients.
- **Packaging**: `client-fx/packaging/build-installer.ps1` runs `jlink` (runtime without `--strip-native-commands`, because the app starts the server with `runtime\bin\java.exe`) and `jpackage`, producing `JuryFlow-1.2.0.msi`, per user by default (`%LOCALAPPDATA%\JuryFlow`, `-PerMachine` for Program Files). The server jar and `juryflow.properties` are added as app content next to `JuryFlow.exe`. A second console launcher, `JuryFlowSmoke`, runs `--smoke`: it loads the configuration, starts the server in local mode, calls `/api/health` and exits 0 only when it is UP. The workflow `windows-installer.yml` builds the msi on `windows-latest`, installs it silently, runs `JuryFlowSmoke` against a throwaway PostgreSQL database, checks that no server process is left, uninstalls and checks the folder is gone.
- **Server without Docker**: `scripts/start-server.sh` / `start-server.bat` read `scripts/server.env` and run the server jar.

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
