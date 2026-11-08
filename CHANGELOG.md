# Changelog

All notable changes to JuryFlow. Versions follow `server/pom.xml`, `client/package.json` and `desktop/package.json`, which are released together.

## Unreleased

### Added
- `scripts/demo-up.sh` and `scripts/demo-down.sh` (with `--reset`): start and stop the demo backend with a generated or given `DEMO_PASSWORD`, without touching `.env`.
- `docs/demo-guide.md`: a ten-minute demo path with the demo accounts.
- `scripts/package-delivery.sh`: builds the delivery archives (product: source ZIP, database dump, `EVALUATORS.md`; installer) with `SHA256SUMS`.
- `compose-smoke` CI job (`scripts/compose-smoke.sh`): starts the compose stack with the demo profile, checks health and login, dumps the database, restores it into a fresh volume and checks again.
- Client test coverage with Vitest (v8): `npm run test:coverage`.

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
- Version 1.1.0 for the server, client and desktop shell; `GET /api/health` reports it.
- Client, API, domain, testing and deployment docs, diagrams and screenshots updated.

### Fixed
- Desktop unit tests failed on Node 22 (`node --test test/` treats the folder as a module); the test script now uses a glob. This was the failure behind every red CI run since 1.0.0.

## 1.0.0

### Added
- Course and edition administration, enrolment, milestones, assessment criteria per edition, and Excel student import (all-or-nothing, dry run).
- Project workflow from proposal to closed as an explicit state machine with a `project_event` history; deliverables with versions and review; defence scheduling, jury and session record; jury sheets and final grades; minutes document and PDF; closing.
- Edition comparison.
- High-fidelity client on mock services with HTTP services for the whole API, `mock` / `api` data-source switch, connection status indicator and server health endpoint.
- Electron shell for Windows (`app://juryflow`, save dialog, runtime config, icon) and an NSIS installer (unsigned).
- Production deployment: compose file, nginx example, database backup and restore scripts.
- Demo data profile, API smoke test, browser and desktop end-to-end tests with screenshots.
- CI: server, client and desktop tests, server image build; Windows installer workflow on `v*` tags.
- Technical diagrams, API contract and traceability docs.

### Changed
- Criteria are locked after the first submitted jury sheet.

### Security
- Opaque hashed tokens, login rate limiting, forced password change and password policy, CORS configuration, trusted proxy handling, authorization checked in the service layer.
