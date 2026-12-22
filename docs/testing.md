# Testing

Every suite, what it covers, how to run it, and the results of the last full run (2026-12-18, version 1.2.0, macOS with Docker Desktop for the server and client suites, GitHub-hosted `windows-latest` for the installer). The numbers below were produced by running the commands shown; nothing is estimated.

| Suite | Command | Result of the last run |
| --- | --- | --- |
| Server unit tests | `./scripts/test.sh` (surefire) | **397 passed**, 0 failed (2026-12-22, 1.2.1 code, JDK 21.0.13, run by the lead) |
| Server integration tests | `./scripts/test.sh` (failsafe, Testcontainers) | **191 passed**, 0 failed, `BUILD SUCCESS` (same run) |
| JavaFX client tests | `cd client-fx && ./mvnw -B verify` | **199 passed**, 0 failed, 13 skipped (12 `LifecycleE2ETest` and 1 `ScreenCaptureTest`, which need a server); 212 tests, `BUILD SUCCESS`, 2026-12-22, 1.2.1 code (UI polish), run by the lead |
| JavaFX UI tests (TestFX, headless Monocle) | part of the run above | **78 passed** in 19 classes: `NavigationHistoryTest` 7 (back/forward buttons and shortcuts, breadcrumb click, back to list, sidebar highlight, Defence minutes), `StudentWorkflowTest` 6, `ShellNavigationTest` 6, `ProfessorsAdminScreenTest` 6 (search narrows, clearing reloads the full list, × button, "Clear search", no-results text), `ProfessorWorkflowTest` 6, `StudentsAdminScreenTest` 5, `LoginFlowTest` 5, `EditionAdminScreenTest` 5, `DefenceSchedulingScreenTest` 5, `UiFeedbackTest` 4 (1024 x 700 minimum, success message, discard confirmation), `TablesTest` 4 (tooltips, column widths, loading / error / Retry / empty), `GradingSheetScreenTest` 4, `DefenceSessionScreenTest` 4, `SidebarFooterTest` 3 (footer buttons styled, change password, sign out), `ReadyForDefenceScreenTest` 2, `MinutesScreenTest` 2, `LoginActivityStatesTest` 2 (error then Retry), `LoginActivityScreenTest` 1, `EditionComparisonScreenTest` 1 |
| JavaFX lifecycle e2e | `./scripts/fx-e2e.sh` | **11 passed**, 0 failed, 1 skipped (the state-file step, which needs `-De2e.stateFile`), 2026-12-22 on 1.2.1, real server on port 8091, throwaway PostgreSQL database, through the service classes |
| JavaFX screenshots | `./scripts/fx-capture.sh` | **passed** on a fresh demo server (seeded data only, no test data), 2026-12-22 on 1.2.1: 19 main PNG (1440 x 900), 16 in `extra/` (per role), 21 in `full/`; committed in `client-fx/screenshots/` |
| Windows installer | workflow `windows-installer.yml` dispatched on dev `2e3be97`, run 51129614037, conclusion success, on `windows-latest` | **passed**: silent per-user install, `JuryFlowSmoke.exe` in local mode against the runner's PostgreSQL printed `SMOKE OK: http://127.0.0.1:8092/api/health -> UP version=1.2.1`, silent uninstall; artifact `JuryFlow-1.2.1.msi`, 132,629,240 bytes (about 126.5 MiB), SHA-256 `319d9388df6fd1a1567075f5d5f79591921efc221ec19535cda1b4c0cd421f16` (the msi is rebuilt by every run and is not byte-reproducible). The earlier run 51126093512 on `5c4a8d5` also passed |
| Windows GUI check (real window) | workflow `windows-gui.yml` dispatched on dev `2e3be97`, run 51129619704, conclusion success, on `windows-latest` (earlier run 51126100189 on `5c4a8d5` also passed) | **passed**: msi built and installed silently, the runner's PostgreSQL started with a `juryflow` role and database, `juryflow.properties` in local mode with the demo profile and a generated demo password, the installed `JuryFlow.exe --gui-check` signed in through the real login form as `ana` (student) and `rui` (professor) and grabbed the real window (title bar included) six times: login, student dashboard, project detail, professor dashboard, grading sheet (Lost and found platform, Defended), edition comparison (2025/2026 next to 2026/2027); then the app exited, the bundled server stopped and the msi was uninstalled. The screenshots are in `client-fx/screenshots/windows/` (1024 x 720: the runner screen is 1024 x 768, so the window is fitted to it) |
| Workflow files | `actionlint .github/workflows/*.yml` | no findings (rerun 2026-12-13) |
| Compose smoke (the CI job `compose-smoke`) | `./scripts/compose-smoke.sh` | not rerun in the 2026-12-13 pass (passed on 2026-11-08): health, login as `ana` and `marta`, dump, restore into a fresh volume, health and login again |
| Demo scripts | `./scripts/demo-up.sh`, `./scripts/demo-app.sh`, `./scripts/demo-down.sh --reset` | **passed** 2026-12-18 on macOS (run by the lead, `SERVER_PORT=8081` because 8080 was taken by another program): fresh demo data seeded, health `UP` 1.2.0, demo logins `ana`, `hugo`, `sara`, `rui`, `sofia`, `marta` answered 200, comparison 2025/2026 9 projects / 77.8% / 6.29 days / 13.15 and 2026/2027 8 projects / 100% / 5.2 days / 15.43; `demo-app.sh` opened the JavaFX app against it; the GUI check on macOS signed in as `ana` and `rui` and captured the real window; everything stopped afterwards |
| Delivery package | `./scripts/package-delivery.sh` | **passed** (run with `ALLOW_DIRTY=1`, source ZIP from `HEAD` 8e8a222): product archive 24,787,385 bytes, installer archive 121,922,103 bytes; the checksums in the archives and in `SHA256SUMS` verified |

The server rows are unchanged from the 1.1.0 pass (the server was not modified for 1.2.0). The previous web and desktop client suites were removed with the old client; their last results are in the git history of this file.

## Server (`server/`)

- **Unit tests** (`*Test`, JUnit 5 + Mockito, no Spring context): domain rules (workflow state machine, grade formula, group rules, deadlines, criteria lock), validation, token handling, the login rate limiter, services with mocked repositories, the Excel importer, the password-change gate and the demo seeder.
- **Integration tests** (`*IT`, extend `PostgresIntegrationTest`: the full Spring context on a real PostgreSQL started by Testcontainers): every controller through HTTP with real security (401/403/404/409 and the error codes), Flyway migrations, the whole lifecycle (`WorkflowLifecycleIT`), uploads and downloads, jury grading, minutes PDF.
- Run: `./scripts/test.sh` (Docker must run). It uses the local JDK 21 when there is one, otherwise Maven in a container. Unit only: `cd server && ./mvnw test`.

## JavaFX client (`client-fx/`)

- **Service and HTTP-layer tests** (JUnit 5 + AssertJ): `ApiClientTest` runs the real `ApiClient` against `support/StubServer` (a local `com.sun.net.httpserver` that answers canned JSON and records every request): bearer header, JSON and multipart bodies, error mapping (`code`, `fieldErrors`, 401, 403 `PASSWORD_CHANGE_REQUIRED`, 429 `Retry-After`, 204), downloads and the file name. Service tests of the feature branches follow the same pattern.
- **Service tests** (one class per service, against `StubServer`): project, deliverable, defence, grading, minutes, comparison and the admin services (edition, user, milestone, criteria, import, audit), plus pure validation and grade-preview tests.
- **UI tests** (TestFX 4.0.18, headless Monocle, `ApplicationExtension` and `@Start`, against a `StubServer`): `LoginFlowTest` (wrong password, 429 lock-out with `Retry-After`, forced password change, shell with the admin menu) and `ShellNavigationTest` (student, professor and administrator menus, F1 toggling the help panel, Sign out back to the login with its notice, a 401 returning to the login with "Your session ended"). `ShellNavigationTest` found that the F1 shortcut was never installed (the shell is attached to the scene before its listener was registered); fixed in `ShellController`. The role screens have their own TestFX classes (student and professor workflows, defence scheduling and session, grading sheet, minutes, comparison, the admin screens); each runs against a `StubServer`.
- Run: `cd client-fx && ./mvnw -B test`. Headless is the default (system properties `glass.platform=Monocle`, `monocle.platform=Headless`, `prism.order=sw` in the pom); `-Dheadless=false` shows real windows. Tests tagged `e2e` skip themselves unless `-De2e.baseUrl` is set, so the normal run needs no server.

## JavaFX lifecycle e2e (`./scripts/fx-e2e.sh`)

`scripts/fx-e2e.sh` builds the server jar (`server/mvnw -DskipTests package`), creates a throwaway role and database (`juryflow_e2e`) on the local PostgreSQL, starts the jar with the `demo` profile on port 8091 with a random `DEMO_PASSWORD` and random admin credentials kept in a temp folder, waits for `GET /api/health`, runs `LifecycleE2ETest` with `-De2e.baseUrl`, and then (always) stops the server and drops the database and role. The repository's `.env` is never read. The `up`, `down` and `keep` sub-commands leave the server running for other scripts.

`LifecycleE2ETest` (10 ordered steps, no UI, plus two helper steps that leave a project at `DEFENDED` and one at `DEFENCE_SCHEDULED` and write the state file for the screenshots):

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

Real result of the last run (2026-12-22, 1.2.1): `Tests run: 12, Failures: 0, Errors: 0, Skipped: 1`, `BUILD SUCCESS`, with the steps written against `AuthService`, `ProjectService`, `DeliverableService`, `DefenceService`, `GradingService`, `MinutesService` and the admin services; the database and role were dropped afterwards.

## JavaFX screenshots (`./scripts/fx-capture.sh`)

`scripts/fx-capture.sh` starts a fresh throwaway demo server (`fx-e2e.sh up`, own database, port 8091, no throwaway admin so that only the seeded demo accounts exist), waits until the log shows "Seeded demo data" (the seeder runs after `/api/health` reports UP), and runs `ScreenCaptureTest` (tag `capture`, skipped without `-Dcapture.baseUrl`). It creates **no test data**: every screen is opened on a seeded demo project found by its theme through the services (`docs/demo-guide.md` lists them), signed in as the demo account that fits:

- main set `client-fx/screenshots/NN-<screen>.png` (1440 x 900): the student dashboard, project and deliverable screens as `ana` (Smart campus occupancy monitor, in progress), the proposal form as `hugo` (no group), the professor dashboard, the proposal review on Student wellbeing check-in (under evaluation, with the decision form), the deliverable review and the comparison of the two editions as `carlos`, the session record on Energy dashboard for student residences as `carlos`, the scheduling screen with Accessible route planner in the ready list, the grading sheet on Lost and found platform (fill-in) and the minutes and project page of Campus bike sharing analytics (closed) as `rui`, and the four administration screens as `marta`;
- `extra/`: other roles and states: `sara` on the closed project (final grade 16.10 / 20), `bruno` (proposed), `iris` (changes requested), `katia` (final submitted), the admin reassignment card, the submitted grading sheet and closed session of the closed project, a draft minutes view, the supervisor's read-only grading sheet and others;
- `full/`: the same screens at full height (1440 px wide) when the page is taller than the window.

Result 2026-12-18: `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; no "e2e" or test names appear in any screen. Seed data noticed while checking: the closed project's last update is in December 2026 although the milestone deadlines are in 2027 (the demo history is dated relative to today, the milestones are fixed).

## Windows installer

`.github/workflows/windows-installer.yml` (tags `v*`, manual dispatch, pull requests touching `client-fx/`) on `windows-latest`: installs WiX 3 if missing, runs `build-installer.ps1`, uploads the msi, starts the runner's PostgreSQL and creates a throwaway role and database, installs the msi silently (per user), checks that `JuryFlow.exe`, `JuryFlowSmoke.exe`, `runtime\bin\java.exe`, `server\juryflow-server.jar` and `juryflow.properties` exist, runs `JuryFlowSmoke.exe` in local mode with a temporary config (`JURYFLOW_CONFIG`) and requires a `SMOKE OK ... UP` line and no leftover server process, uninstalls silently and checks the folder is gone; logs are uploaded. `ci.yml` has the `client-fx` job (`./mvnw -B verify`, headless) and the `server` job.

**Result:** the first run of this workflow on `dev` `7f634fb` (run 50297679329, `windows-latest`) succeeded, see the table at the top; I did not run it myself. `build-installer.sh` (app-image dry run on macOS/Linux) exists but I did not run it. **Not checked:** `-PerMachine`, a physical Windows machine, code signing, and the native Save As dialog.

## Demo, compose and delivery scripts

- `./scripts/demo-up.sh` / `demo-down.sh`: tested by hand with a throwaway compose project (`juryflow-delivery`): first start (generated password), second start (reuses it), `DEMO_PASSWORD` different from the stored one (refused), stop (data kept, restart continues), `--reset` (volume and `.demo/` gone, the next start seeds again with the password given).
- `./scripts/compose-smoke.sh`: the compose-smoke CI job. Start with the demo profile, `GET /api/health`, log in as two demo users, `db-dump.sh`, delete the volume, start a fresh database, `db-restore.sh`, start the server, health and login again; the containers, the volume and the temporary env file are removed on exit.
- `./scripts/package-delivery.sh`: builds `delivery/` (source ZIP from `git archive HEAD`, database dump from a throwaway demo stack, Windows installer, `EVALUATORS.md`, `SHA256SUMS`, two archives). Run with `ALLOW_DIRTY=1` while changes are uncommitted; the source ZIP then contains HEAD only. The archive contents and checksums were checked after the run; the installer inside was not run (no Windows).

## Not covered

- The Windows installer has not been run on a Windows machine by this branch; the native Save As dialog (`FileChooser`) is not exercised by any automated test.
- The GitHub workflows have not run on GitHub with these changes.
- Load, accessibility audits and a second screen resolution.
- The server suites were not rerun for 1.2.0 (the server did not change).
