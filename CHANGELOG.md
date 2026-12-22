# Changelog

All notable changes to JuryFlow. Versions follow `server/pom.xml` and `client-fx/pom.xml`, which are released together (before 1.2.0 the previous web client and desktop shell were versioned with them).

## 1.2.1

### Changed
- UI polish of the JavaFX client: sidebar footer actions, one button hierarchy, back/forward navigation with clickable breadcrumbs, search that clears back to the full list, table empty, loading and error states, "Defence minutes" naming, confirmations and success messages.
- Version 1.2.1 for the server and the client.

## 1.2.0

### Changed
- The client is now a JavaFX desktop application (`client-fx/`, Java 21, OpenJFX 21.0.13.1). It replaces the previous web client and its desktop shell, which are removed. Same functional screens: sign-in and forced password change, student, professor and administrator screens, server connection indicator, F1 help. One `ApiClient` is the only HTTP code; services per feature; one stylesheet.
- Version 1.2.0 for the server and the client; `GET /api/health` reports it.
- Docs, diagrams and test documentation describe the JavaFX client, local and remote mode and the standalone installer. The low-fidelity prototype stays as the Phase 3 prototype.

### Added
- Windows standalone installer `JuryFlow-1.2.0.msi` (jlink runtime and jpackage, per user by default, `-PerMachine` optional) with the server jar bundled. The app reads `juryflow.properties` in `local` mode (starts the bundled server on 127.0.0.1 and stops it on exit; PostgreSQL is required) or `remote` mode. A console launcher `JuryFlowSmoke` runs `--smoke`. The server log is `%APPDATA%\JuryFlow\logs\server.log`.
- `scripts/start-server.sh` and `start-server.bat` with `scripts/server.env.example`: run the server without Docker (`docs/deployment.md`, "Without Docker").
- CI: the `client-fx` job (`./mvnw verify`, headless TestFX) and the `windows-installer` workflow (build, silent install, smoke test, uninstall).
- `scripts/fx-e2e.sh` (whole lifecycle through the client services against a throwaway demo server and database) and `scripts/fx-capture.sh` (screenshots of every screen).
- Client tests: service tests on a stub HTTP server, TestFX sign-in and shell tests (headless Monocle), lifecycle e2e.

### Fixed
- The F1 help shortcut was never installed after sign-in.
- The edition comparison counted rejected proposals as 0 days in `averageDaysToApproval`; it now averages only the projects that were approved (null when none was), as `docs/api.md` says.
- The demo data now has a finished 2025/2026 edition and a project in every workflow state in 2026/2027 (demo profile only).

### Removed
- The previous web client, its desktop shell and their scripts.

## Unreleased

### Added
- `scripts/demo-up.sh` and `scripts/demo-down.sh` (with `--reset`): start and stop the demo backend with a generated or given `DEMO_PASSWORD`, without touching `.env`.
- `docs/demo-guide.md`: a ten-minute demo path with the demo accounts.
- `scripts/package-delivery.sh`: builds the delivery archives (product: source ZIP, database dump, `EVALUATORS.md`; installer) with `SHA256SUMS`.
- `compose-smoke` CI job (`scripts/compose-smoke.sh`): starts the compose stack with the demo profile, checks health and login, dumps the database, restores it into a fresh volume and checks again.
- Test coverage measurement for the previous web client.

### Changed
- `docs/testing.md` has the current counts and the client coverage; README and `AGENTS.md` describe the new scripts.

## 1.1.0

### Added
- Administrator endpoints and screens: professors (list, create, grant or revoke administrator) and login activity.
- Edition edit and delete (an edition that still has data cannot be deleted: `EDITION_NOT_EMPTY`).
- Supervisor reassignment on a project (`SUPERVISOR_CHANGE_NOT_ALLOWED` when the project state does not allow it).
- A student can read their own final grade (`GRADE_NOT_AVAILABLE` until it is published).
- Concurrent defence scheduling test.
- Windows installer smoke test in CI: the installer is installed silently, the installed app is launched, the login screen is checked and the app is uninstalled.

### Changed
- Version 1.1.0 for the server and the previous clients; `GET /api/health` reports it.
- Client, API, domain, testing and deployment docs, diagrams and screenshots updated.

### Fixed
- The previous desktop shell's unit tests failed on Node 22; the test script was fixed. This was the failure behind every red CI run since 1.0.0.

## 1.0.0

### Added
- Course and edition administration, enrolment, milestones, assessment criteria per edition, and Excel student import (all-or-nothing, dry run).
- Project workflow from proposal to closed as an explicit state machine with a `project_event` history; deliverables with versions and review; defence scheduling, jury and session record; jury sheets and final grades; minutes document and PDF; closing.
- Edition comparison.
- High-fidelity client on mock services with HTTP services for the whole API, `mock` / `api` data-source switch, connection status indicator and server health endpoint.
- A Windows desktop shell for the previous web client, with an unsigned installer.
- Production deployment: compose file, nginx example, database backup and restore scripts.
- Demo data profile, API smoke test, end-to-end tests with screenshots.
- CI: server and client tests, server image build; Windows installer workflow on `v*` tags.
- Technical diagrams, API contract and traceability docs.

### Changed
- Criteria are locked after the first submitted jury sheet.

### Security
- Opaque hashed tokens, login rate limiting, forced password change and password policy, CORS configuration, trusted proxy handling, authorization checked in the service layer.
