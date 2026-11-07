# Testing

Every suite, what it covers, how to run it, and the results of the last full run (2026-11-07, macOS, Docker Desktop). The numbers below were produced by running the commands shown; nothing is estimated.

| Suite | Command | Result of the last run |
| --- | --- | --- |
| Server unit tests | `./scripts/test.sh` (surefire) | **347 passed**, 0 failed |
| Server integration tests | `./scripts/test.sh` (failsafe, Testcontainers) | **148 passed**, 0 failed, `BUILD SUCCESS` in 1:10 min |
| Client typecheck | `cd client && npm run typecheck` | no errors |
| Client tests | `cd client && npm test` | **416 passed** in 51 files |
| Client build | `cd client && npm run build` | static export, 23 pages |
| Desktop shell tests | `cd desktop && npm test` | **25 passed** |
| Installed-app window check (macOS stand-in) | `node desktop/scripts/installed-smoke.mjs --launch <electron> --launch-arg .` | passed (see below) |
| Workflow files | `actionlint .github/workflows/*.yml` | no findings |
| Browser e2e | `./scripts/client-e2e.sh` | **passed**, 38 screenshots |
| Desktop e2e | `./scripts/client-e2e.sh desktop` | **passed** |
| Admin smoke (empty server) | `./scripts/client-api-smoke.sh` | **passed**, 14 screenshots |
| Final screenshots | `./scripts/client-e2e.sh capture` | 21 screenshots, 1440 x 900 |

The server suites ran on this branch's `server/`. The browser and desktop e2e need endpoints that the backend checkout in `../juryflow-backend` was adding at the same time (`my-grade`, edition edit and delete, supervisor reassignment, login audit). That checkout did not compile its tests at the time (one unfinished integration test), so the e2e ran against a **snapshot copy** of its working tree with that one file left out (`BACKEND_DIR=<snapshot>`; the checkout itself was not modified). Once the backend is merged, run the e2e from this repository without `BACKEND_DIR`.

## Server (`server/`)

- **Unit tests** (`*Test`, JUnit 5 + Mockito, no Spring context): domain rules (workflow state machine, grade formula, group rules, deadlines, criteria lock), validation, token handling, the login rate limiter, services with mocked repositories, the Excel importer, the password-change gate and the demo seeder.
- **Integration tests** (`*IT`, extend `PostgresIntegrationTest`: the full Spring context on a real PostgreSQL started by Testcontainers): every controller through HTTP with real security (401/403/404/409 and the error codes), Flyway migrations, the whole lifecycle (`WorkflowLifecycleIT`), uploads and downloads, jury grading, minutes PDF.
- Run: `./scripts/test.sh` (Docker must run). It uses the local JDK 21 when there is one, otherwise Maven in a container. Unit only: `cd server && ./mvnw test`.

## Client (`client/`)

- **Unit and component tests**: Vitest 5 + React Testing Library, 416 tests in 51 files. Services: the mock services (workflow, validation, grade calculation, import, deliverable versions, criteria lock, comparison) and every HTTP service against `fetch` mocked with JSON in the exact shape of `docs/api.md` (`test-utils/fake-api.ts`): auth, users, students, editions (including the comparison and `locked`), projects, deliverables (multipart, download), defences, grading (`{scores}`), minutes (PDF), health, audit (login activity), users (professors, admin rights). The HTTP client itself: error codes, `fieldErrors`, 401, 403 `PASSWORD_CHANGE_REQUIRED`, 429 `Retry-After`, 204, timeouts, downloads. Screens: every screen renders and its main interactions work (forced password change, login lockout, criteria lock, comparison charts, downloads, connection indicator, the final grade of a student, supervisor reassignment, professors, login activity, edition edit and delete with confirmation).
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

Real result of the last run (fresh database): all steps passed; 38 screenshots in `client/screenshots/e2e/`; criteria lock `false` before grading and `true` after; minutes PDF 2832 bytes, text checked; comparison checked.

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

## Not covered

- The installer has been built but never run on Windows; the native Save As dialog and the Windows installer UI are not exercised by any automated test, and the new Windows smoke test has not run yet.
- The GitHub workflows (`ci.yml`, `desktop-windows.yml`) have not run on GitHub; their syntax was checked locally (`actionlint`).
- Load, accessibility audits and browsers other than Chromium.
