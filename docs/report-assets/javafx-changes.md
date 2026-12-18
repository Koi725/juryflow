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
| Installer | previous unsigned Windows installer 1.1.0 | `JuryFlow-1.2.0.msi` (jlink runtime + jpackage, per user `%LOCALAPPDATA%\JuryFlow`, `-PerMachine` optional, not code-signed); TODO: file size and SHA-256 from the Windows CI run | `client-fx/packaging/` |
| Repository modules | `server/`, `client/`, `desktop/` | `server/`, `client-fx/` (`client/` and `desktop/` removed by Agent C) | `AGENTS.md`, `README.md` |
| Windows CI | previous installer workflow | `windows-installer.yml` (build msi, silent install, `JuryFlowSmoke` against a throwaway PostgreSQL, uninstall); `ci.yml` has the `client-fx` job | |

## Tests (real numbers, 2026-12-18)

| Suite | Result |
| --- | --- |
| `cd client-fx && ./mvnw test` (offline) | 114 tests: 103 passed, 11 skipped (need a server), 0 failed |
| `./scripts/fx-e2e.sh` (`LifecycleE2ETest`, through the services) | 10 passed, 0 failed, 0 skipped, server on :8091, throwaway PostgreSQL 16 database |
| TestFX UI tests | 11 passed (`LoginFlowTest` 5, `ShellNavigationTest` 6); role screens still to add |
| Screenshots | dry run only (19 PNG, placeholders); final run pending |
| Server suites | unchanged: 397 unit + 187 integration (2026-12-13) |
| Removed with the old client | Vitest (524 tests, 63 files), desktop shell tests (42), Playwright browser e2e (38 screenshots), Electron e2e, admin smoke, installed-app smoke |

Coverage figures of the old client (lines 93.27%) no longer apply; there is no coverage measurement for `client-fx` yet.

## Screens and screenshots

- Screens are the same functional set (sign-in, forced password change, student dashboard / proposal / project / deliverables, professor dashboard / proposal review / deliverable review / defence scheduling / session / grading / minutes / comparison, administration of editions, students, professors, login activity, supervisor reassignment). TODO: exact JavaFX screen names and FXML file names once merged.
- Screenshot catalogue (`screenshots.md`) lists `client/screenshots/final/` (21) and `client/screenshots/e2e/` (41); those folders are removed. New location: `client-fx/screenshots/` (`NN-<screen>.png`, 1440 x 900), TODO: count and list after `scripts/fx-capture.sh`.
- `docs/user-guide.md` image links still point to the old folders until the new screenshots exist.

## Diagrams (re-rendered 2026-12-18)

- `docs/diagrams/07-architecture` (.puml, .svg, .png): the client box is now the JavaFX client (views, services, ApiClient, config and local launcher).
- `docs/diagrams/08-deployment` (.puml, .svg, .png): Windows PC with the JavaFX app (jpackage installer), optional local mode (bundled server jar plus PostgreSQL), remote mode through nginx.
- `docs/diagrams/09-infrastructure` (.mmd, .png): same change, GitHub box says "Windows installer (jpackage)".
- Diagrams 01 to 06 are unchanged (domain and workflow did not change).

## Documents rewritten

`README.md`, `AGENTS.md`, `docs/architecture.md` (client layers, run modes), `docs/testing.md`, `docs/demo-guide.md`, `docs/deployment.md` (CORS note), `docs/traceability.md` (note + NFR-01), `docs/user-guide.md` (screenshot note, Save As, server address), `docs/diagrams/README.md`.

Not yet updated in this pack (still describe 1.1.0): `architecture-facts.md` (stack table, module table, deployment components), `quality-facts.md` (CI status, test totals), `tests.md`, `screenshots.md`, `tasks.md` (T05), `requirements.md` and `functional-mapping.md` (screen column, NFR-01).
