# Testing

Every suite, what it covers, how to run it, and the results of the last full run (2026-12-13, macOS, Docker Desktop, version 1.1.0, branch `dev`, after the UI redesign and the delivery work were merged). The numbers below were produced by running the commands shown; nothing is estimated.

| Suite | Command | Result of the last run |
| --- | --- | --- |
| Server unit tests | `./scripts/test.sh` (surefire) | **397 passed**, 0 failed |
| Server integration tests | `./scripts/test.sh` (failsafe, Testcontainers) | **187 passed**, 0 failed, `BUILD SUCCESS` in 1:53 min |
| Client typecheck | `cd client && npm run typecheck` | no errors |
| Client tests | `cd client && npm test` | **524 passed** in 63 files |
| Client coverage | `cd client && npm run test:coverage` (Vitest, v8) | lines **93.27%** (2883/3091), statements **90.35%** (3383/3744), branches **84.16%** (2031/2413), functions **90.71%** (1163/1282); the same 524 tests |
| Client build | `cd client && npm run build` | static export, 23 pages, no errors |
| Desktop shell tests | `cd desktop && npm test` | **42 passed** |
| Installed-app window check (macOS stand-in) | `node desktop/scripts/installed-smoke.mjs --launch <electron> --launch-arg .` | not run in the 2026-12-13 pass (last passed on 1.0.0, see below) |
| Workflow files | `actionlint .github/workflows/*.yml` | no findings (rerun 2026-12-13) |
| Compose smoke (the CI job `compose-smoke`) | `./scripts/compose-smoke.sh` | not rerun in the 2026-12-13 pass (passed on 2026-11-08): health, login as `ana` and `marta`, dump, restore into a fresh volume, health and login again |
| Demo scripts | `./scripts/demo-up.sh`, `./scripts/demo-down.sh`, `./scripts/demo-down.sh --reset` | not rerun as a suite in the 2026-12-13 pass (passed on 2026-11-08; `demo-up.sh` and `demo-down.sh --reset` ran inside the delivery package build): start, rerun, stop with data kept, reset, restart with a custom `DEMO_PASSWORD`, refusal of a different password on existing data |
| Delivery package | `./scripts/package-delivery.sh` | **passed** (run with `ALLOW_DIRTY=1`, source ZIP from `HEAD` 8e8a222): product archive 24,787,385 bytes, installer archive 121,922,103 bytes; the checksums in the archives and in `SHA256SUMS` verified |
| Browser e2e | `./scripts/client-e2e.sh` | **passed**, 38 screenshots |
| Desktop e2e | `./scripts/client-e2e.sh desktop` | **passed** |
| Admin smoke (empty server) | `./scripts/client-api-smoke.sh` | **passed**, 14 screenshots |
| Final screenshots | `./scripts/client-e2e.sh capture` | **passed**, 21 screenshots, 1440 x 900, light theme |

All suites ran from this repository (the backend and client changes are merged). `GET /api/health` on the e2e backend reported `"version":"1.1.0"`. The Windows install smoke test only runs on GitHub (`windows-latest`) on a `v*` tag or by manual dispatch.

**Client coverage.** Measured over every file under `client/src` except tests, type-only files (`src/types`), `src/test-utils` and `.d.ts`; the HTML report goes to `client/coverage/` (gitignored). The lowest areas are the edition service and its validation (about 80% of lines) and the mock health service (not used by any screen). There is no coverage threshold in CI.

**Compose smoke in CI.** `.github/workflows/ci.yml` has a `compose-smoke` job that runs `./scripts/compose-smoke.sh` on pull requests and on pushes to `dev`. It has not run on GitHub yet; the script was run locally (above) and the workflow file passes `actionlint`.

## Server (`server/`)

- **Unit tests** (`*Test`, JUnit 5 + Mockito, no Spring context): domain rules (workflow state machine, grade formula, group rules, deadlines, criteria lock), validation, token handling, the login rate limiter, services with mocked repositories, the Excel importer, the password-change gate and the demo seeder.
- **Integration tests** (`*IT`, extend `PostgresIntegrationTest`: the full Spring context on a real PostgreSQL started by Testcontainers): every controller through HTTP with real security (401/403/404/409 and the error codes), Flyway migrations, the whole lifecycle (`WorkflowLifecycleIT`), uploads and downloads, jury grading, minutes PDF.
- Run: `./scripts/test.sh` (Docker must run). It uses the local JDK 21 when there is one, otherwise Maven in a container. Unit only: `cd server && ./mvnw test`.

## Client (`client/`)

- **Unit and component tests**: Vitest 5 + React Testing Library, 524 tests in 63 files. Services: the mock services (workflow, validation, grade calculation, import, deliverable versions, criteria lock, comparison) and every HTTP service against `fetch` mocked with JSON in the exact shape of `docs/api.md` (`test-utils/fake-api.ts`): auth, users, students, editions (including the comparison and `locked`), projects, deliverables (multipart, download), defences, grading (`{scores}`), minutes (PDF), health, audit (login activity), users (professors, admin rights). The HTTP client itself: error codes, `fieldErrors`, 401, 403 `PASSWORD_CHANGE_REQUIRED`, 429 `Retry-After`, 204, timeouts, downloads. Screens: every screen renders and its main interactions work (forced password change, login lockout, criteria lock, comparison charts, downloads, connection indicator, the final grade of a student, supervisor reassignment, professors, login activity, edition edit and delete with confirmation).
- Run: `cd client && npm test` (typecheck: `npm run typecheck`, build: `npm run build`).
- The mock and the HTTP services are tested separately; the mocks follow the same contract (shapes, error codes) so both data sources behave alike, but there is no single suite that runs against both.

## Desktop shell (`desktop/`)

- **Unit tests** (Node's built-in test runner, no install needed): runtime config loading, the CSP builder, the `app://juryflow` protocol (path handling, traversal), the navigation policy, the save-file helper (names, Save As, cancel, size limit).
- **Electron smoke** (`npm run smoke`): starts the real app on the built client and checks the origin (`app://juryflow`), rendering, the preload bridge, that no Node APIs reach the page and that there are no CSP violations.
- Run: `cd desktop && npm test`; `npm run build:client && npm run smoke`.

## Browser e2e (`./scripts/client-e2e.sh`)

Starts the real backend with docker compose (project `juryflow-e2e-client`, demo profile, throwaway env file with random credentials; the repository's `.env` is never touched), builds the client in `api` mode, serves it on :3000 and drives it with Playwright. Each person has an own browser context and every screen is reached by clicking. It covers:

1. admin registers and enrols two students; the server connection indicator shows "Server connected"
2. a new student signs in and is forced to change the password (dedicated screen, no navigation)
3. proposal with a second student; a professor evaluates and approves with a supervisor; the **admin reassigns the supervisor** (Carlos to Sofia and back, shown in the history)
4. intermediate deliverable (real PDF upload); the supervisor comments and acknowledges
5. final deliverable (real ZIP); the project becomes `FINAL_SUBMITTED`
6. the supervisor schedules the defence with 3 jury members (the server then refuses a supervisor change with `409 SUPERVISOR_CHANGE_NOT_ALLOWED`); the jury records and closes the session
7. all three jury members grade; the criteria are then **locked** (screen read-only, the API answers `409 CRITERIA_LOCKED`)
8. the minutes PDF is downloaded and checked (`%PDF-` header, size, end marker and, when `pdftotext` is installed, its text: theme, students, jury, supervisor, room, grades, no draft marker); the project is closed
9. the student project page shows **"Your final grade"** (the same number as `GET /api/projects/{id}/my-grade`); before closing the page says it is available after closing, the API answers `409 GRADE_NOT_AVAILABLE`, and a non-member gets 403
10. the **edition comparison** screen shows the edition (skipped with a message when the backend has no comparison endpoint)
11. admin housekeeping: create a professor, grant and revoke admin (no button on your own row), edit the academic year of a throw-away edition, delete it after confirming, see the plain-words refusal when deleting the demo edition (`EDITION_NOT_EMPTY`), and read the **login activity** (a failed attempt with its reason, and a successful one)

Real result of the last run (fresh database): all steps passed; 38 screenshots in `client/screenshots/e2e/`; criteria lock `false` before grading and `true` after; minutes PDF 2824 bytes, text checked; comparison checked.

Other sub-commands: `up` / `down` (only the backend), `run` (against a running backend), `capture` (the final screenshots), `desktop`. `BACKEND_DIR=<checkout>` starts the backend from another checkout.

## Desktop e2e (`./scripts/client-e2e.sh desktop`)

With the backend running (after the browser e2e, so that a graded project exists), starts the **real Electron app in `api` mode** with a config file and checks, through `app://juryflow`: the login screen renders; an unauthenticated call is answered 401 (so CORS allows the app origin); sign-in works; the Students screen loads admin data; a real `minutes.pdf` fetched by the page is written by the save bridge, with `Content-Disposition` visible to the page; no CSP or CORS console messages. Real result of the last run: passed, origin `app://juryflow`, `minutes.pdf` saved by the bridge. The native Save As dialog itself is not clicked (the test uses the helper's automatic path); the dialog code is unit-tested with a fake dialog.

## Admin smoke (`./scripts/client-api-smoke.sh`)

On an empty server (no demo profile): admin signs in, creates a course and an edition, milestones and criteria (a total of 100.5 is refused, 100 is saved), registers and enrols a student, imports an Excel file (a dry run with an error row blocks the import, a clean one commits and shows the one-time passwords). Dev-server proxy path (no CORS). Last run: passed.

## Final screenshots

`./scripts/client-e2e.sh capture` (backend running, ideally after the e2e): 21 screenshots of every screen in `api` mode, 1440 x 900, into `client/screenshots/final/`.

## Windows installer smoke test (`.github/workflows/desktop-windows.yml`)

On `windows-latest`, after the installer is built, `desktop/scripts/installed-smoke.mjs` installs it silently (`/S`, into a temp folder with `/D=`), starts the installed `JuryFlow.exe` with `--remote-debugging-port`, attaches Playwright over CDP to its window, asserts that the window is `app://juryflow`, that the heading is "JuryFlow", that the login form and the preload bridge are present, saves a screenshot, quits the app, runs the uninstaller silently (`Uninstall JuryFlow.exe /S _?=<dir>`) and asserts the files are gone. The workflow uploads the installer and the screenshot as artifacts (the screenshot also when the check fails).

**What was checked locally (macOS, no Windows available):** the workflow YAML parses and `actionlint` reports nothing (including shellcheck of the shell steps); `node --check` accepts the script; and the part that does not depend on Windows (start a program with a debugging port, attach Playwright over CDP, find the `app://` window, read the page, take the screenshot, stop the process) was run for real against the Electron app in development mode (`--launch <electron> --launch-arg .`): origin `app://juryflow`, heading "JuryFlow", login form and bridge present, screenshot written. **Not checked:** the NSIS silent install and uninstall themselves and the Windows process handling (`taskkill`); they run for the first time on GitHub.

## Demo, compose and delivery scripts

- `./scripts/demo-up.sh` / `demo-down.sh`: tested by hand with a throwaway compose project (`juryflow-delivery`): first start (generated password), second start (reuses it), `DEMO_PASSWORD` different from the stored one (refused), stop (data kept, restart continues), `--reset` (volume and `.demo/` gone, the next start seeds again with the password given).
- `./scripts/compose-smoke.sh`: the compose-smoke CI job. Start with the demo profile, `GET /api/health`, log in as two demo users, `db-dump.sh`, delete the volume, start a fresh database, `db-restore.sh`, start the server, health and login again; the containers, the volume and the temporary env file are removed on exit.
- `./scripts/package-delivery.sh`: builds `delivery/` (source ZIP from `git archive HEAD`, database dump from a throwaway demo stack, Windows installer, `EVALUATORS.md`, `SHA256SUMS`, two archives). Run with `ALLOW_DIRTY=1` while changes are uncommitted; the source ZIP then contains HEAD only. The archive contents and checksums were checked after the run; the installer inside was not run (no Windows).

## Not covered

- The installer has been built but never run on Windows; the native Save As dialog and the Windows installer UI are not exercised by any automated test, and the new Windows smoke test has not run yet.
- The GitHub workflows (`ci.yml` including `compose-smoke`, `desktop-windows.yml`) have not run on GitHub with these changes; their syntax was checked locally (`actionlint`).
- Load, accessibility audits and browsers other than Chromium.
