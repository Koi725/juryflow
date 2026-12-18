# AGENTS.md

Conventions for anyone (human or tool) working in this repository.

## Project

JuryFlow manages university group projects per course edition, from proposal to jury grading and closing. See [README](README.md), [docs/architecture.md](docs/architecture.md) and [docs/domain.md](docs/domain.md).

## Repository layout

```
juryflow/
  server/       Spring Boot API (Java 21, Maven, Flyway, PostgreSQL)
  client-fx/    JavaFX desktop client (Java 21, Maven, OpenJFX): screens, services, ApiClient, config, local server launcher,
                packaging/ (jpackage inputs, icon, juryflow.properties), screenshots/
  deploy/       production compose file and the nginx example (docker-compose.prod.yml, nginx/)
  .github/      CI (tests, server image build) on push/PR; `windows-installer.yml` builds, installs, smoke-tests and uninstalls the msi on `windows-latest` (tags, manual, client-fx pull requests)
  prototypes/   low-fidelity wireframes (spec for the client screens)
  scripts/      dev-up.sh, dev-down.sh, demo-up.sh, demo-down.sh, test.sh, compose-smoke.sh, package-delivery.sh, db-dump.sh, db-restore.sh,
                fx-e2e.sh (lifecycle e2e of the JavaFX services against a throwaway demo server), fx-capture.sh (screenshots),
                capture-prototype.sh
  docs/         api.md (the contract), domain.md (rules), architecture.md, deployment.md, demo-guide.md, testing.md,
                traceability.md, diagrams/
  docker-compose.yml  .env.example  README.md  AGENTS.md  CONTRIBUTING.md
```

`docs/api.md` is the source of truth for the client; `docs/domain.md` holds the rules behind it; `docs/testing.md` records what each test suite covers and how to run it; `docs/deployment.md` and `deploy/` describe the production setup.

## Server

Package by feature under `server/src/main/java/pt/ua/juryflow/`:

```
common/       config (security, CORS, rate limit), error handling, shared base classes
auth/         login, logout, tokens (opaque, hashed), login rate limit
user/         users, roles, current-user endpoint, forced password change, admin bootstrap
edition/      courses, editions, enrolment, edition comparison
milestone/    milestones (INTERMEDIATE / FINAL) of an edition
criterion/    grading criteria of an edition (locked after the first submitted jury sheet)
importer/     Excel import of students (all-or-nothing, dry run)
project/      proposals, evaluation, decisions, the workflow state machine and its events
deliverable/  uploads, versions, review, download
defence/      scheduling, jury, session record
grading/      jury sheets, final grades
minutes/      minutes document and PDF, closing the project
health/       GET /api/health (database check, no token)
demo/         demo data, only with the "demo" profile
```

Tests mirror the same feature folders under `server/src/test/java`. Unit tests are named `*Test`, integration tests `*IT`.

### Rules

- Small classes, one responsibility. Readable names. No clever tricks.
- Encapsulation: private fields, no setters unless needed; behaviour lives on the entity where it belongs. Entities are created through constructors or static factories that validate.
- Constructor injection only.
- DTOs (Java records) at the API boundary; entities are never exposed.
- Validate every input (`jakarta.validation` on DTOs, guards in domain code).
- Authorization is checked in the service layer, server-side (`AccessGuard`), never only in controllers or the client.
- The project workflow is an explicit state machine (enum + allowed transitions). Every transition writes a `project_event` row.
- Schema changes only through new Flyway migrations (`V<n>__description.sql`). Never edit an applied migration. Hibernate runs with `ddl-auto: validate`.
- Configuration through environment variables. No credentials in code or committed files.
- Errors: throw an `ApiException` subclass; `GlobalExceptionHandler` turns it into the standard JSON error.

### Testing

- Unit tests: JUnit 5 + Mockito, no Spring context.
- Integration tests: extend `PostgresIntegrationTest` (Testcontainers PostgreSQL, full context).
- Run everything with `./scripts/test.sh`. The client suites (`cd client-fx && ./mvnw test`) and the e2e are in [docs/testing.md](docs/testing.md).

## Client conventions

The client lives in `client-fx/` (JavaFX 21, Java 21, Maven). It is a desktop application: no web view, no HTML. Package `pt.ua.juryflow.client`, by feature, like the server:

```
client-fx/src/main/java/pt/ua/juryflow/client/
  common/api/        ApiClient (the ONLY HTTP code), ApiException (status + server error code), Json, Multipart, DownloadedFile
  common/model/      DTO records shared by features (users, editions, projects, enums) and the small services built on them
  common/config/     juryflow.properties loading (local | remote mode)
  common/            AppServices (every service on one ApiClient), AppContext (services, session, navigator)
  common/ui/         BaseController (background work, messages), Navigator, Screen (every screen, its view and audience),
                     ScreenFrame, StatusBadge, Formats, Dialogs, FileSaver, StartupView
  common/text/       ErrorMessages, StatusTexts, HelpContent (read the JSON copy under resources text/)
  common/session/    Session (who is signed in)
  shell/  help/      the frame around every screen (menu by role, connection, F1 help panel)
  local/             LocalServer: starts the bundled server jar as a child process (local mode), health probe, smoke check
  <feature>/model/   DTO records of that feature + <Feature>Service (blocking calls, one method per endpoint)
  <feature>/         controllers (one per FXML) and small view helpers
  auth/ project/ deliverable/ defence/ grading/ minutes/ comparison/ admin/
client-fx/src/main/resources/pt/ua/juryflow/client/
  fxml/<feature>/    one FXML per screen
  css/theme.css      the ONE stylesheet (colours as looked-up variables, component style classes)
  text/              shared copy: errors.json (friendly error texts), status.json (workflow states), help.json (help panel, glossary)
  img/               app icon
client-fx/src/test/java/pt/ua/juryflow/client/
  support/           StubServer (local HTTP server with canned JSON), TestFX helpers
  <feature>/         service tests against StubServer, controller/screen tests with TestFX
  e2e/               LifecycleE2ETest (tag `e2e`, runs only with -De2e.baseUrl)
```

- **Controllers -> services -> ApiClient.** A controller never builds a URL, never imports `java.net.http` and never touches `ApiClient` directly: it calls a `*Service` from `AppServices`. Only `ApiClient` sends HTTP. Controllers stay thin: read the inputs, call the service, show the result; rules belong to the server (the client only hides what a role may not do).
- **DTOs are Java records** in `<feature>/model/`, mirroring `server/src/main/java/**/dto` and `docs/api.md` (read both before adding a field). Unknown JSON fields are ignored by `Json.mapper()`.
- **Background work.** Service calls block, so they never run on the JavaFX thread: use `BaseController.run(work, onSuccess[, onError])`, which runs the call in a `javafx.concurrent.Task` on a worker thread with the loading overlay, and delivers the result (or a friendly error) on the FX thread.
- **Errors.** `ApiException` keeps the server's `code`; friendly texts live in `text/errors.json`, field errors are shown next to the field, `403 PASSWORD_CHANGE_REQUIRED` opens the password screen, `401` clears the session and returns to sign-in, `429` shows the `Retry-After` time. The token is kept in memory only.
- **FXML** only under `resources/.../fxml/<feature>/`, one controller per file, `fx:id` and handler names that say what they are. No logic in FXML.
- **Styling.** One `theme.css`. No inline styles (`setStyle`, `style=` attributes) and no colours in Java or FXML; use style classes. Shared copy (error texts, state labels and explanations, help) lives in the `text/` resources; screen labels live in the FXML or next to the controller that uses them.
- **Files.** Deliverables go up through `Multipart`; downloads (deliverables, `minutes.pdf`) come back as `DownloadedFile` and are saved through a `FileChooser`.
- **Modes.** `local` starts the bundled server (`local/LocalServer`), `remote` uses `server.url` (keys of `client-fx/packaging/juryflow.properties`). The client does not care which one it is talking to.
- **Tests.** JUnit 5 + AssertJ. Services and `ApiClient` are tested against `StubServer` (no mocking of HTTP classes); screens with TestFX in headless Monocle mode (`./mvnw test` is headless by default, `-Dheadless=false` shows windows). The whole lifecycle is covered by `scripts/fx-e2e.sh`. A change to an endpoint means changing the DTO, the service, the StubServer test and `docs/api.md` together.

## Git

Commit style and branching are in [CONTRIBUTING.md](CONTRIBUTING.md). Commits are made by the maintainer, not by tooling.
