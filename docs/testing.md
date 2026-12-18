# Testing

Every suite, what it covers, how to run it, and the results of the last full run (server suites: 2026-12-13, macOS, Docker Desktop, version 1.1.0, branch `dev`; JavaFX client rows: 2026-12-18, version 1.2.0). The numbers below were produced by running the commands shown; nothing is estimated.

| Suite | Command | Result of the last run |
| --- | --- | --- |
| Server unit tests | `./scripts/test.sh` (surefire) | **397 passed**, 0 failed |
| Server integration tests | `./scripts/test.sh` (failsafe, Testcontainers) | **187 passed**, 0 failed, `BUILD SUCCESS` in 1:53 min |
| JavaFX client tests (offline) | `cd client-fx && ./mvnw -B test` | **10 passed**, 0 failed, 10 skipped (the 10 skipped are `LifecycleE2ETest`, which needs a server), 2026-12-18 on branch `feature/fx-tests-docs` (only `ApiClientTest` existed there; tests of the other branches are not counted yet) |
| JavaFX lifecycle e2e | `./scripts/fx-e2e.sh` | **10 passed**, 0 failed, 0 skipped, 2026-12-18, real server on port 8091, throwaway PostgreSQL 16 database; calls go through `ApiClient` with raw JSON, not yet through the service classes (see below) |
| JavaFX UI tests (TestFX, headless) | `cd client-fx && ./mvnw test` | **not run yet** (waiting for the UI shell) |
| JavaFX screenshots | `./scripts/fx-capture.sh` | **not run yet** |
| Windows installer | TODO(Agent C) | not run by this branch |
| Workflow files | `actionlint .github/workflows/*.yml` | no findings (rerun 2026-12-13) |
| Compose smoke (the CI job `compose-smoke`) | `./scripts/compose-smoke.sh` | not rerun in the 2026-12-13 pass (passed on 2026-11-08): health, login as `ana` and `marta`, dump, restore into a fresh volume, health and login again |
| Demo scripts | `./scripts/demo-up.sh`, `./scripts/demo-down.sh`, `./scripts/demo-down.sh --reset` | not rerun as a suite in the 2026-12-13 pass (passed on 2026-11-08; `demo-up.sh` and `demo-down.sh --reset` ran inside the delivery package build): start, rerun, stop with data kept, reset, restart with a custom `DEMO_PASSWORD`, refusal of a different password on existing data |
| Delivery package | `./scripts/package-delivery.sh` | **passed** (run with `ALLOW_DIRTY=1`, source ZIP from `HEAD` 8e8a222): product archive 24,787,385 bytes, installer archive 121,922,103 bytes; the checksums in the archives and in `SHA256SUMS` verified |

The server rows are unchanged from the 1.1.0 pass (the server was not modified for 1.2.0). The Electron/Next.js client and its suites (Vitest, desktop shell, Playwright e2e, installed-app smoke) are removed together with `client/` and `desktop/`; their last results are in the git history of this file.

## Server (`server/`)

- **Unit tests** (`*Test`, JUnit 5 + Mockito, no Spring context): domain rules (workflow state machine, grade formula, group rules, deadlines, criteria lock), validation, token handling, the login rate limiter, services with mocked repositories, the Excel importer, the password-change gate and the demo seeder.
- **Integration tests** (`*IT`, extend `PostgresIntegrationTest`: the full Spring context on a real PostgreSQL started by Testcontainers): every controller through HTTP with real security (401/403/404/409 and the error codes), Flyway migrations, the whole lifecycle (`WorkflowLifecycleIT`), uploads and downloads, jury grading, minutes PDF.
- Run: `./scripts/test.sh` (Docker must run). It uses the local JDK 21 when there is one, otherwise Maven in a container. Unit only: `cd server && ./mvnw test`.

## JavaFX client (`client-fx/`)

- **Service and HTTP-layer tests** (JUnit 5 + AssertJ): `ApiClientTest` runs the real `ApiClient` against `support/StubServer` (a local `com.sun.net.httpserver` that answers canned JSON and records every request): bearer header, JSON and multipart bodies, error mapping (`code`, `fieldErrors`, 401, 403 `PASSWORD_CHANGE_REQUIRED`, 429 `Retry-After`, 204), downloads and the file name. Service tests of the feature branches follow the same pattern.
- **UI tests** (TestFX 4.0.18, headless Monocle, `ApplicationExtension` and `@Start`): sign-in screen (render, wrong credentials, 429 lock-out message, forced password change route) and at least one screen per role, against a `StubServer`. TODO: add the counts once the UI is merged.
- Run: `cd client-fx && ./mvnw -B test`. Headless is the default (system properties `glass.platform=Monocle`, `monocle.platform=Headless`, `prism.order=sw` in the pom); `-Dheadless=false` shows real windows. Tests tagged `e2e` skip themselves unless `-De2e.baseUrl` is set, so the normal run needs no server.

## JavaFX lifecycle e2e (`./scripts/fx-e2e.sh`)

`scripts/fx-e2e.sh` builds the server jar (`server/mvnw -DskipTests package`), creates a throwaway role and database (`juryflow_e2e`) on the local PostgreSQL, starts the jar with the `demo` profile on port 8091 with a random `DEMO_PASSWORD` and random admin credentials kept in a temp folder, waits for `GET /api/health`, runs `LifecycleE2ETest` with `-De2e.baseUrl`, and then (always) stops the server and drops the database and role. The repository's `.env` is never read. The `up`, `down` and `keep` sub-commands leave the server running for other scripts.

`LifecycleE2ETest` (10 ordered steps, no UI):

1. health is `UP`; the admin signs in; the demo edition is found
2. the admin registers and enrols two students
3. the new student is refused with `403 PASSWORD_CHANGE_REQUIRED`, changes the password, signs in again
4. the student proposes a project with the second student; a professor starts the evaluation and approves with a supervisor (`SUPERVISOR_ASSIGNED`)
5. intermediate deliverable (PDF bytes, downloaded back and compared) and final deliverable (a real ZIP); the project becomes `FINAL_SUBMITTED`; `my-grade` is refused with `GRADE_NOT_AVAILABLE`
6. the supervisor sees it awaiting review, comments and acknowledges
7. the supervisor schedules the defence with three jury members (`DEFENCE_SCHEDULED`)
8. a jury member records the session and closes it (`DEFENDED`)
9. all three jury members submit scores (`GRADED`); the final grades lie between the scores given
10. minutes JSON (`official`) and PDF (`%PDF-` header, more than 1000 bytes), the project is closed, and the student's `my-grade` returns the grade on the scale of 20

Real result of the last run (2026-12-18): `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; the database and role were dropped afterwards. Limitation: the steps call `ApiClient` with raw JSON because the feature services were still stubs on this branch. TODO: switch to `ProjectService`, `DeliverableService`, `DefenceService`, `GradingService` and `MinutesService` after the merge, and re-run.

## JavaFX screenshots (`./scripts/fx-capture.sh`)

TODO: not run yet. It will start the same throwaway demo server, run the lifecycle, and write one 1440 x 900 PNG per screen into `client-fx/screenshots/` (`NN-<screen>.png`).

## Windows installer

TODO(Agent C): how the installer is built and smoke-tested, and what was and was not run.

## Demo, compose and delivery scripts

- `./scripts/demo-up.sh` / `demo-down.sh`: tested by hand with a throwaway compose project (`juryflow-delivery`): first start (generated password), second start (reuses it), `DEMO_PASSWORD` different from the stored one (refused), stop (data kept, restart continues), `--reset` (volume and `.demo/` gone, the next start seeds again with the password given).
- `./scripts/compose-smoke.sh`: the compose-smoke CI job. Start with the demo profile, `GET /api/health`, log in as two demo users, `db-dump.sh`, delete the volume, start a fresh database, `db-restore.sh`, start the server, health and login again; the containers, the volume and the temporary env file are removed on exit.
- `./scripts/package-delivery.sh`: builds `delivery/` (source ZIP from `git archive HEAD`, database dump from a throwaway demo stack, Windows installer, `EVALUATORS.md`, `SHA256SUMS`, two archives). Run with `ALLOW_DIRTY=1` while changes are uncommitted; the source ZIP then contains HEAD only. The archive contents and checksums were checked after the run; the installer inside was not run (no Windows).

## Not covered

- The Windows installer has not been run on a Windows machine by this branch; the native Save As dialog (`FileChooser`) is not exercised by any automated test.
- The GitHub workflows have not run on GitHub with these changes.
- Load, accessibility audits and a second screen resolution.
- The server suites were not rerun for 1.2.0 (the server did not change).
