# Facts that changed with the JavaFX client (version 1.2.0)

The other files of this pack describe the 1.1.0 state (Next.js static export + Electron). This file lists every fact that is different now, so that the report can be corrected in one pass. Rows marked TODO depend on work that was not finished when this file was written.

## Technology

| Topic | Before (1.1.0) | Now (1.2.0) | Where |
| --- | --- | --- | --- |
| Client technology | Next.js 16 static export, React 19, TypeScript, Tailwind | JavaFX desktop application, Java 21, FXML + one CSS theme | `client-fx/` |
| Desktop shell | Electron 45, electron-builder (NSIS), `app://juryflow` | none: the JavaFX app is the desktop app; packaged with `jpackage` (bundled Java runtime) | `client-fx/packaging/`, TODO(Agent C) |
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
| `cd client-fx && ./mvnw -B verify` | 179 tests in 37 classes: 166 passed, 13 skipped (need a server), 0 failed |
| TestFX UI tests (part of the above) | 51 passed in 14 classes |
| `./scripts/fx-e2e.sh` (`LifecycleE2ETest`, through the services) | 11 passed, 1 skipped (state-file step), 0 failed, server on :8091, throwaway PostgreSQL 16 database |
| `./scripts/fx-capture.sh` | passed: 19 main + 12 extra + 17 full-page PNG |
| Windows installer workflow (run 50297679329, dev `7f634fb`) | success: silent install, `SMOKE OK: http://127.0.0.1:8092/api/health -> UP version=1.2.0`, silent uninstall |
| Server suites (dev `7f634fb`, 2026-12-18, `./scripts/test.sh`) | 397 unit + 187 integration passed, 0 failed, `BUILD SUCCESS` in 1:46 min |
| Removed with the old client | Vitest (524 tests, 63 files), desktop shell tests (42), Playwright browser e2e (38 screenshots), Electron e2e, admin smoke, installed-app smoke |

Coverage figures of the old client (lines 93.27%) no longer apply; there is no coverage measurement for `client-fx` yet.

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

Screenshots (`client-fx/screenshots/`, 1440 x 900, taken by `scripts/fx-capture.sh` against the demo server after the lifecycle e2e; the earlier catalogue `screenshots.md` of `client/screenshots/final/` (21) and `e2e/` (41) is obsolete, those folders are removed):

- Main set (19): `01-login`, `02-student-dashboard`, `03-proposal-form` (a student who already has a project), `04-project-detail`, `05-deliverable-submission`, `06-professor-dashboard`, `07-proposal-review` (a pending proposal with the decision form), `08-deliverable-review`, `09-edition-comparison`, `10-defence-scheduling`, `11-defence-session`, `12-grading-sheet` (supervisor, read only, closed project), `13-minutes` (official), `14-project-staff`, `15-edition-admin` (a course and an edition selected), `16-students-admin`, `17-professors-admin`, `18-login-activity`, `19-account`; file names are `NN-<screen>.png`.
- `extra/` (12): `student-closed-dashboard`, `student-closed-project` (the final grade card, 15.00 / 20), `student-proposal-form` (the empty form), `admin-project-supervisor` (the reassignment card on an in-progress project), `admin-minutes`, `jury-grading-fill-in` (a defended project), `jury-grading-submitted` (locked sheet and final grades), `jury-session-fill-in`, `jury-session-closed`, `jury-minutes-draft`, `jury-dashboard`, `supervisor-grading-readonly`.
- `full/` (17): the same screens at full height where the page is taller than the window: `04-project-detail`, `05-deliverable-submission`, `06-professor-dashboard`, `09-edition-comparison`, `10-defence-scheduling`, `11-defence-session`, `14-project-staff`, `15-edition-admin`, `16-students-admin` and `extra-admin-minutes`, `extra-admin-project-supervisor`, `extra-jury-dashboard`, `extra-jury-grading-submitted`, `extra-jury-minutes-draft`, `extra-jury-session-closed`, `extra-jury-session-fill-in`, `extra-student-closed-project`.
- `docs/user-guide.md` links the main set and the `extra/` views.

## Diagrams (re-rendered 2026-12-18)

- `docs/diagrams/07-architecture` (.puml, .svg, .png): the client box is now the JavaFX client (views, services, ApiClient, config and local launcher).
- `docs/diagrams/08-deployment` (.puml, .svg, .png): Windows PC with the JavaFX app (jpackage installer), optional local mode (bundled server jar plus PostgreSQL), remote mode through nginx.
- `docs/diagrams/09-infrastructure` (.mmd, .png): same change, GitHub box says "Windows installer (jpackage)".
- Diagrams 01 to 06 are unchanged (domain and workflow did not change).

## Documents rewritten

`README.md`, `AGENTS.md`, `docs/architecture.md` (client layers, run modes), `docs/testing.md`, `docs/demo-guide.md`, `docs/deployment.md` (CORS note), `docs/traceability.md` (note + NFR-01), `docs/user-guide.md` (screenshot note, Save As, server address), `docs/diagrams/README.md`.

Not yet updated in this pack (still describe 1.1.0): `architecture-facts.md` (stack table, module table, deployment components), `quality-facts.md` (CI status, test totals), `tests.md`, `screenshots.md`, `tasks.md` (T05), `requirements.md` and `functional-mapping.md` (screen column, NFR-01).
