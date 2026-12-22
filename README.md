# JuryFlow

Project workflow and jury management system for university group projects.

A project goes through: proposal, evaluation, supervisor assignment, intermediate deliverables, final submission, defence in front of a jury, per-criterion scoring, individual final grades, jury minutes (PDF) and closing. Every action is kept in an audit history. Editions (course + academic year) are isolated but comparable.

Roles are `STUDENT` and `PROFESSOR` (admin is a flag on a professor). Supervisor and jury member are assignments on a project, not roles.

## What is in the box

- **Server**: Spring Boot 4 (Java 21), PostgreSQL, Flyway. Token authentication, rate-limited login, forced password change, courses and editions, enrolment and Excel import, milestones and criteria (locked after the first submitted jury sheet), the project state machine, deliverable uploads with versions, defences and session records, jury grading, minutes as JSON and PDF, edition comparison, `GET /api/health`, demo data.
- **Client**: a JavaFX desktop application (`client-fx/`, Java 21, OpenJFX 21.0.13.1, version 1.2.1). Every screen talks to the server through one `ApiClient`. Screens: sign-in and forced password change; student dashboard, proposal, project (with the student's own final grade once the project is closed), deliverables; professor dashboard, proposal and deliverable review, defence scheduling, session record, grading, minutes, edition comparison; administration of editions (edit the year, delete with confirmation, milestones, criteria), students, professors (create, grant or revoke admin) and the login activity log; project page with supervisor reassignment for administrators; server connection indicator.
- **Windows standalone app**: the client is packaged with `jpackage` as a Windows installer that bundles a Java runtime and the server jar. It runs in **local mode** (the app starts the bundled server as a child process on `127.0.0.1` and stops it on exit; PostgreSQL must be reachable) or **remote mode** (it talks to a server you name). The installer is `JuryFlow-1.2.1.msi` (per user, `%LOCALAPPDATA%\JuryFlow`, no administrator prompt; PostgreSQL is not bundled). It also installs a console launcher `JuryFlowSmoke` that checks the installation (`--smoke`).
- **Demo and delivery**: `scripts/demo-up.sh` / `demo-down.sh` for a presentation, [docs/demo-guide.md](docs/demo-guide.md), `scripts/package-delivery.sh` for the ZIP archives, and a `compose-smoke` CI job that starts the compose stack, dumps and restores the database.
- **Production setup**: `deploy/` (compose file, nginx example) and `scripts/db-dump.sh` / `db-restore.sh`, described in [docs/deployment.md](docs/deployment.md).

## Repository layout

| Path | Content |
| --- | --- |
| `server/` | Spring Boot API (Java 21, Maven) |
| `client-fx/` | JavaFX desktop client (Maven module `juryflow-client-fx`): screens, services, `ApiClient`, config, local server launcher, jpackage inputs, tests |
| `deploy/` | Production compose file and nginx example |
| `.github/` | CI workflows |
| `prototypes/` | Low-fidelity prototype of the main screens |
| `scripts/` | `dev-up.sh`, `dev-down.sh`, `demo-up.sh`, `demo-down.sh`, `test.sh`, `compose-smoke.sh`, `package-delivery.sh`, `db-dump.sh`, `db-restore.sh`, `start-server.sh`, `start-server.bat`, `fx-e2e.sh`, `fx-capture.sh`, `capture-prototype.sh` |
| `docs/` | `user-guide.md`, `glossary.md`, `api.md`, `domain.md`, `architecture.md`, `deployment.md`, `demo-guide.md`, `testing.md`, `traceability.md`, `diagrams/` |

## Quickstart

Requirements: Docker (with Compose).

```bash
cp .env.example .env     # fill in POSTGRES_PASSWORD, ADMIN_USERNAME, ADMIN_PASSWORD
./scripts/dev-up.sh      # builds the server image and starts PostgreSQL + server
```

The server listens on `http://localhost:8080`. On first start, if the `users` table is empty and `ADMIN_USERNAME` / `ADMIN_PASSWORD` are set, an admin professor is created. Check it is up:

```bash
curl -s localhost:8080/api/health        # {"status":"UP","database":"UP"}, no token needed
```

Stop with `./scripts/dev-down.sh` (add `--volumes` to also delete the database).

### Demo profile

For a ready-made course (professors `marta` (admin), `carlos`, `rui`, `sofia`; students `ana`, `bruno`, ...; one course with two editions, milestones and criteria. 2026/2027 has a project in every workflow state (proposed to closed) and 2025/2026 is a finished edition with nine projects, rejections, approvals spread over days and final grades, so the edition comparison has something to compare; accounts and projects in [docs/demo-guide.md](docs/demo-guide.md)) start the server with the demo profile. Every demo account gets the password from `DEMO_PASSWORD` (there is no default):

```bash
# in .env
SPRING_PROFILES_ACTIVE=demo
DEMO_PASSWORD=choose-a-long-password
```

`docker-compose.yml` passes `SPRING_PROFILES_ACTIVE`, `DEMO_PASSWORD` and `CORS_ALLOWED_ORIGINS` through to the server.

### Demo scripts

For a presentation, the scripts set the demo profile up for you, without touching `.env`:

```bash
./scripts/demo-up.sh               # starts PostgreSQL + server with the demo profile, generates DEMO_PASSWORD (or use your own:
                                   # DEMO_PASSWORD=... ./scripts/demo-up.sh), waits for /api/health, prints the accounts and the password
./scripts/demo-down.sh             # stops it, keeps the data
./scripts/demo-down.sh --reset     # stops it and deletes the demo data; the next demo-up.sh seeds it again
```

The settings are kept in `.demo/env` (gitignored). A ten-minute path through the product with these accounts is in [docs/demo-guide.md](docs/demo-guide.md).

### Delivery package

```bash
./scripts/package-delivery.sh      # needs Docker, git, zip, node; builds delivery/ (gitignored)
```

It produces two archives (so that uploads stay small): `juryflow-product-<version>.zip` (source ZIP from `git archive HEAD`, database dump with schema and demo data, `EVALUATORS.md`, `SHA256SUMS`) and `juryflow-installer-<version>.zip` (the Windows installer, `EVALUATORS.md`, `SHA256SUMS`), plus a `SHA256SUMS` of both. Commit first: the source ZIP contains only what is committed (`ALLOW_DIRTY=1` overrides the check).

## API

[docs/api.md](docs/api.md) is the contract: every endpoint, who may call it, request and response shapes, error codes (`code` on every error), the forced password change and the login rate limit. Rules behind the endpoints: [docs/domain.md](docs/domain.md).

## Client (JavaFX)

Requirements: JDK 21. The Maven wrapper downloads everything else (OpenJFX comes from Maven Central).

```bash
cd client-fx
./mvnw javafx:run                                  # starts the app; by default it talks to http://localhost:8080 (remote mode)
JURYFLOW_CONFIG=/path/to/juryflow.properties ./mvnw javafx:run   # or: ./mvnw javafx:run -Djavafx.args="--config=/path/to/juryflow.properties"
```

Start a server first (`./scripts/demo-up.sh` gives you the demo accounts on port 8080). Sign in as `marta`, `carlos`, `ana`... with the demo password.

**Modes.** The mode is set in `juryflow.properties` (keys are documented in `client-fx/packaging/juryflow.properties`; the file is looked up in this order: `--config=<path>`, `JURYFLOW_CONFIG`, next to the installed app, `%APPDATA%\JuryFlow\juryflow.properties`, built-in defaults):

- **remote** (the default): the app talks to `server.url` (for example the production server behind nginx). Nothing else runs on the PC.
- **local**: the app starts the server jar (`local.server-jar`) with the bundled Java runtime as a child process on `127.0.0.1:<local.port>`, waits for `/api/health`, and stops it when the window closes. The server needs a PostgreSQL database (`local.db.url`, user and password in the same file). If the server cannot start, the app shows the reason and the log file path.

**Windows installer** ([client-fx/packaging/README.md](client-fx/packaging/README.md)): on Windows with JDK 21 and WiX 3, `.\client-fx\packaging\build-installer.ps1` (add `-PerMachine` for Program Files) builds `client-fx\target\installer\JuryFlow-1.2.0.msi`: the client, the server jar and a Java runtime. Install silently with `msiexec /i JuryFlow-1.2.0.msi /qn`, remove with `msiexec /x`. The shipped `juryflow.properties` has `mode=local`; the app needs PostgreSQL ([docs/deployment.md](docs/deployment.md), "Without Docker" and "Windows installer"). The server log is `%APPDATA%\JuryFlow\logs\server.log`. A server without Docker: `scripts/start-server.sh` / `start-server.bat` with `scripts/server.env`.

Installer built by the `windows-installer.yml` run 50297679329 on `dev` `7f634fb` (conclusion success): `JuryFlow-1.2.0.msi`, 132,580,088 bytes (about 126.4 MiB), SHA-256 `0a41ece70fb9e0e69159564c1f67b65b8e92bc8026dedc562f4dd157d5840ff4`. The SHA-256 belongs to the artifact of that run: the msi is rebuilt by every run and is not byte-reproducible.

## Tests

Every suite, what it covers, how to run it and the last real results: [docs/testing.md](docs/testing.md). In short:

```bash
./scripts/test.sh                       # server: unit + integration (Testcontainers, Docker must run)
cd client-fx && ./mvnw test             # client: unit tests, StubServer service tests, TestFX UI tests (headless, Monocle)
./scripts/fx-e2e.sh                     # whole lifecycle through the client's HTTP layer against a throwaway demo server (needs PostgreSQL)
./scripts/fx-capture.sh                 # screenshots of every screen, 1440 x 900, into client-fx/screenshots/
```

CI (`.github/workflows`): `ci.yml` runs the client (`client-fx`, `./mvnw verify`, headless TestFX) and the server (`./mvnw verify`, Testcontainers) jobs on every push and pull request; `windows-installer.yml` (tags `v*`, manual run, and pull requests touching `client-fx/`) builds the msi on `windows-latest`, installs it silently, runs `JuryFlowSmoke` against a throwaway PostgreSQL database, uninstalls it and uploads the msi and the logs.

## Prototypes

`prototypes/low-fidelity/` holds the non-functional, greyscale wireframes of the main screens (a Next.js export, kept as the Phase 3 prototype). See its [README](prototypes/low-fidelity/README.md).

## Documentation

- [User guide](docs/user-guide.md) (student, professor, administrator) and [Glossary](docs/glossary.md)
- [API](docs/api.md) and [Domain](docs/domain.md)
- [Architecture](docs/architecture.md) and [diagrams](docs/diagrams/)
- [Deployment](docs/deployment.md)
- [Testing](docs/testing.md)
- [Traceability](docs/traceability.md)
- [Agent / contributor conventions](AGENTS.md) and [Contributing](CONTRIBUTING.md)
