# Facts that changed with the JavaFX client (version 1.2.0)

The other files of this pack describe the 1.1.0 state (Next.js static export + Electron). This file lists every fact that is different now, so that the report can be corrected in one pass.

## Technology

| Topic | Before (1.1.0) | Now (1.2.0) | Where |
| --- | --- | --- | --- |
| Client technology | Next.js 16 static export, React 19, TypeScript, Tailwind | JavaFX desktop application, Java 21, FXML + one CSS theme | `client-fx/` |
| Desktop shell | Electron 45, electron-builder (NSIS), `app://juryflow` | none: the JavaFX app is the desktop app; packaged with `jpackage` (bundled Java runtime) | `client-fx/packaging/` |
| UI toolkit version | - | OpenJFX 21.0.13.1 (newest line that runs on Java 21) | `client-fx/pom.xml` |
| Client libraries | `fetch`, Vitest, React Testing Library, Playwright | `java.net.http` (ApiClient), Jackson 2.23.1, JUnit 5.14.5, AssertJ 3.27.7, TestFX 4.0.18, Monocle 21.0.2 | `client-fx/pom.xml` |
| Client and server version | 1.1.0 | 1.2.0 (`client-fx/pom.xml`; the server is bumped to 1.2.0 by Agent C) | `GET /api/health` reports `version` |
| Build tool of the client | npm | Maven wrapper (`./mvnw`), `./mvnw javafx:run` for development | |
| Data sources | `DATA_SOURCE` = `mock` or `api` | no mock mode: one `ApiClient`; tests use `StubServer` | |
| Run modes (new) | - | `remote` (talks to `server-url`) and `local` (starts the bundled server jar as a child process on 127.0.0.1, needs PostgreSQL) | `common/config`, `local/` |
| Configuration | JSON config file (`juryflow.config.json`) / env | `juryflow.properties` (`--config`, `JURYFLOW_CONFIG`, app folder, `%APPDATA%\JuryFlow`) | |
| CORS | must allow `app://juryflow` | not needed by the JavaFX client (not a browser); server setting unchanged | `docs/deployment.md` |
| Server | Spring Boot 4, Java 21 | unchanged | |
| Installer | previous unsigned Windows installer 1.1.0 | `JuryFlow-1.2.0.msi` (jlink runtime + jpackage, per user `%LOCALAPPDATA%\JuryFlow`, `-PerMachine` optional, not code-signed); 132,580,088 bytes (about 126.4 MiB), SHA-256 `0a41ece70fb9e0e69159564c1f67b65b8e92bc8026dedc562f4dd157d5840ff4` of the artifact of run 50297679329 (the msi is rebuilt by every run and is not byte-reproducible) | `client-fx/packaging/` |
| Repository modules | `server/`, `client/`, `desktop/` | `server/`, `client-fx/` (`client/` and `desktop/` removed by Agent C) | `AGENTS.md`, `README.md` |
| Windows CI | previous installer workflow | `windows-installer.yml` (build msi, silent install, `JuryFlowSmoke` against a throwaway PostgreSQL, uninstall); `ci.yml` has the `client-fx` job | |

## Tests (real numbers, 2026-12-18)

| Suite | Result |
| --- | --- |
| `cd client-fx && ./mvnw -B test` (final 1.2.0 code) | 186 tests: 173 passed, 13 skipped (need a server), 0 failed |
| TestFX UI tests (part of the above) | 52 passed in 14 classes |
| `./scripts/fx-e2e.sh` (`LifecycleE2ETest`, through the services) | 11 passed, 1 skipped (state-file step), 0 failed, server on :8091, throwaway PostgreSQL 16 database |
| `./scripts/fx-capture.sh` | passed on the seeded demo data: 19 main + 16 extra + 21 full-page PNG |
| Windows installer workflow (run 50297679329, dev `7f634fb`) | success: silent install, `SMOKE OK: http://127.0.0.1:8092/api/health -> UP version=1.2.0`, silent uninstall |
| Server suites (final 1.2.0 code, 2026-12-18, `./scripts/test.sh`) | 397 unit + 191 integration passed, 0 failed, `BUILD SUCCESS` in 1:39 min |
| Windows GUI check (`windows-gui.yml`, run 50311951507) | success: installed msi, local mode with demo data, real window driven as `ana` and `rui`, 6 real-window screenshots in `client-fx/screenshots/windows/`, uninstall |
| Demo scripts on macOS (`demo-up.sh`, `demo-app.sh`, `demo-down.sh --reset`) | passed, see docs/testing.md |
| Removed with the old client | Vitest (524 tests, 63 files), desktop shell tests (42), Playwright browser e2e (38 screenshots), Electron e2e, admin smoke, installed-app smoke |

Coverage figures of the old client (lines 93.27%) no longer apply; there is no coverage measurement for `client-fx` yet.

## Demo data and comparison (1.2.0)

- The demo profile seeds two editions of the course: 2025/2026 (finished: 9 projects, 2 rejected, 6 closed, approvals 2 to 12 days after the proposal, 17 final grades from 8.60 to 17.80) and 2026/2027 (one project in each state from Proposed to Closed). Accounts and projects: docs/demo-guide.md.
- Edition comparison with this data: 2025/2026 approval 77.8%, 6.3 days to approval, average grade 13.15; 2026/2027 approval 100%, 5.2 days, average grade 15.43.
- Fix: the average days to approval now counts approved projects only (before, rejected projects counted as 0 days).
- Milestone types are shown as "Intermediate" and "Final" (were the raw values).

## Screens and screenshots

The 18 entries of the `Screen` enum (`common/ui/Screen.java`), plus the sign-in view (`auth/login.fxml`) and the forced password change (`auth/change-password.fxml`, also reached as `ACCOUNT`). Name, title in the app, audience:

| Enum name | Title | Audience, menu group |
| --- | --- | --- |
| `STUDENT_DASHBOARD` | Dashboard | student, My project |
| `PROPOSAL_FORM` | Proposal | student, My project |
| `PROJECT_DETAIL` | Project | student, My project |
| `DELIVERABLE_SUBMISSION` | Submit deliverable | student, My project |
| `PROFESSOR_DASHBOARD` | Dashboard | professor, Projects |
| `PROPOSAL_REVIEW` | Proposal review | professor, Projects |
| `DELIVERABLE_REVIEW` | Deliverable review | professor, Projects |
| `EDITION_COMPARISON` | Edition comparison | professor, Projects |
| `DEFENCE_SCHEDULING` | Scheduling and jury | professor, Defences |
| `DEFENCE_SESSION` | Session record | professor, Defences |
| `GRADING_SHEET` | Grading sheet | professor, Defences |
| `MINUTES` | Minutes | professor, Defences |
| `PROJECT_STAFF` | Project | professor (opened from other screens, no menu entry) |
| `EDITION_ADMIN` | Editions | administrator, Administration |
| `STUDENTS_ADMIN` | Students | administrator, Administration |
| `PROFESSORS_ADMIN` | Professors | administrator, Administration |
| `LOGIN_ACTIVITY` | Login activity | administrator, Administration |
| `ACCOUNT` | Change password | everyone (no menu entry) |

Screenshots (`client-fx/screenshots/`, 1440 x 900, taken by `scripts/fx-capture.sh` on a fresh demo server with the seeded demo data only, see `docs/demo-guide.md`; the earlier catalogue `screenshots.md` of `client/screenshots/final/` (21) and `e2e/` (41) is obsolete, those folders are removed):

- Main set (19), `NN-<screen>.png`: `01-login`, `02-student-dashboard` (ana), `03-proposal-form` (hugo, no group), `04-project-detail` (ana, Smart campus occupancy monitor, in progress), `05-deliverable-submission` (ana), `06-professor-dashboard` (carlos), `07-proposal-review` (carlos, Student wellbeing check-in, under evaluation, decision form), `08-deliverable-review` (carlos, Milestone 1 waiting), `09-edition-comparison` (carlos, 2025/2026 next to 2026/2027), `10-defence-scheduling` (rui, Accessible route planner in the ready list), `11-defence-session` (carlos, Energy dashboard, session open), `12-grading-sheet` (rui, Lost and found platform, nothing submitted), `13-minutes` (rui, Campus bike sharing analytics, official), `14-project-staff` (rui, the closed project and its history), `15-edition-admin` (marta, a course and an edition selected, both editions listed), `16-students-admin`, `17-professors-admin`, `18-login-activity`, `19-account`.
- `extra/` (16): `student-closed-dashboard`, `student-closed-project` (sara, final grade 16.10 / 20), `student-proposal-form`, `student-proposed` (bruno), `student-changes-requested` (iris, with the evaluator's comment), `student-final-submitted` (katia), `admin-project-supervisor` (reassignment card), `admin-minutes`, `jury-grading-fill-in`, `jury-grading-submitted` (carlos, locked sheet and final grades), `jury-session-fill-in`, `jury-session-closed` (with the recorded notes), `jury-minutes-draft`, `jury-dashboard` (sofia), `supervisor-grading-readonly`, `supervisor-review-decided`.
- `full/` (21): full-height versions of the longer pages: `04-project-detail`, `05-deliverable-submission`, `06-professor-dashboard`, `09-edition-comparison`, `10-defence-scheduling`, `11-defence-session`, `13-minutes`, `14-project-staff`, `15-edition-admin`, `16-students-admin` and eleven `extra-*` pages (admin-minutes, admin-project-supervisor, jury-dashboard, jury-grading-submitted, jury-minutes-draft, jury-session-closed, jury-session-fill-in, student-changes-requested, student-closed-project, student-final-submitted, student-proposed).
- `docs/user-guide.md` links the main set and the `extra/` views.

## Diagrams (re-rendered 2026-12-18)

- `docs/diagrams/07-architecture` (.puml, .svg, .png): the client box is now the JavaFX client (views, services, ApiClient, config and local launcher).
- `docs/diagrams/08-deployment` (.puml, .svg, .png): Windows PC with the JavaFX app (jpackage installer), optional local mode (bundled server jar plus PostgreSQL), remote mode through nginx.
- `docs/diagrams/09-infrastructure` (.mmd, .png): same change, GitHub box says "Windows installer (jpackage)".
- Diagrams 01 to 06 are unchanged (domain and workflow did not change).

## Documents rewritten

`README.md`, `AGENTS.md`, `docs/architecture.md` (client layers, run modes), `docs/testing.md`, `docs/demo-guide.md`, `docs/deployment.md` (CORS note), `docs/traceability.md` (note + NFR-01), `docs/user-guide.md` (screenshot note, Save As, server address), `docs/diagrams/README.md`.

Not yet updated in this pack (still describe 1.1.0): `architecture-facts.md` (stack table, module table, deployment components), `quality-facts.md` (CI status, test totals), `tests.md`, `screenshots.md`, `tasks.md` (T05), `requirements.md` and `functional-mapping.md` (screen column, NFR-01).

## Demo data (new in this pack)

The demo profile now seeds two editions of the course PROJ: 2026/2027 with eight projects, one in each workflow state from Proposed to Closed, and 2025/2026 with nine projects of history (closed, rejected, one never finished) so that the comparison shows two editions (approval rate 77.8% against 100%, days to approval 6.3 against 5.2, average grade 13.15 against 15.43, in the 2026-12-18 capture). Details in `docs/demo-guide.md`.
