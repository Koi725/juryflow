# JuryFlow

Project workflow and jury management system for university group projects.

A project goes through: proposal, evaluation, supervisor assignment, intermediate deliverables, final submission, defence in front of a jury, per-criterion scoring, individual final grades, jury minutes (PDF) and closing. Every action is kept in an audit history. Editions (course + academic year) are isolated but comparable.

Roles are `STUDENT` and `PROFESSOR` (admin is a flag on a professor). Supervisor and jury member are assignments on a project, not roles.

## What is in the box

- **Server**: Spring Boot 4 (Java 21), PostgreSQL, Flyway. Token authentication, rate-limited login, forced password change, courses and editions, enrolment and Excel import, milestones and criteria (locked after the first submitted jury sheet), the project state machine, deliverable uploads with versions, defences and session records, jury grading, minutes as JSON and PDF, edition comparison, `GET /api/health`, demo data.
- **Client**: Next.js static export. In `api` mode every screen talks to the server; mock services remain for tests and offline demos. Screens: student dashboard, proposal, project (with the student's own final grade once the project is closed), deliverables; professor dashboard, proposal and deliverable review, defence scheduling, session record, grading, minutes, edition comparison; administration of editions (edit the year, delete with confirmation, milestones, criteria), students, professors (create, grant or revoke admin) and the login activity log; project page with supervisor reassignment for administrators; server connection indicator.
- **Desktop**: an Electron shell for Windows (`app://juryflow`) with a Windows installer (version 1.0.0, not code-signed). The Windows workflow installs it silently on `windows-latest`, launches it, checks that the login screen renders from `app://juryflow`, and uninstalls it.
- **Production setup**: `deploy/` (compose file, nginx example) and `scripts/db-dump.sh` / `db-restore.sh`, described in [docs/deployment.md](docs/deployment.md).

## Repository layout

| Path | Content |
| --- | --- |
| `server/` | Spring Boot API (Java 21, Maven) |
| `client/` | Next.js client: HTTP services for the whole API, mock services for tests and demos |
| `desktop/` | Electron shell for Windows (`app://juryflow`, runtime config, save dialog, NSIS installer, icon) |
| `deploy/` | Production compose file and nginx example |
| `.github/` | CI workflows |
| `prototypes/` | Low-fidelity prototype of the main screens |
| `scripts/` | `dev-up.sh`, `dev-down.sh`, `test.sh`, `db-dump.sh`, `db-restore.sh`, `client-e2e.sh`, `client-api-smoke.sh`, `capture-client.sh`, `capture-prototype.sh` |
| `docs/` | `api.md`, `domain.md`, `architecture.md`, `deployment.md`, `testing.md`, `traceability.md`, `diagrams/` |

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

For a ready-made course (professors `marta` (admin), `carlos`, `rui`, `sofia`; students `ana`, `bruno`, ... ; one edition with milestones and criteria; three projects at different steps) start the server with the demo profile. Every demo account gets the password from `DEMO_PASSWORD` (there is no default):

```bash
# in .env
SPRING_PROFILES_ACTIVE=demo
DEMO_PASSWORD=choose-a-long-password
```

`docker-compose.yml` passes `SPRING_PROFILES_ACTIVE`, `DEMO_PASSWORD` and `CORS_ALLOWED_ORIGINS` (default `http://localhost:3000,app://juryflow`) through to the server.

## API

[docs/api.md](docs/api.md) is the contract: every endpoint, who may call it, request and response shapes, error codes (`code` on every error), the forced password change and the login rate limit. Rules behind the endpoints: [docs/domain.md](docs/domain.md).

## Client and desktop app

```bash
cd client && npm install
npm run dev        # http://localhost:3000, mock data, resets on reload
npm run dev:api    # same, against the real API (backend on :8080; demo accounts if the demo profile is on)
```

`DATA_SOURCE=api` uses the real server for every feature, with no mock fallbacks. Mock accounts (mock mode, password `demo1234`): `ana`, `bruno`, `carlos`, `marta`. Details: [client/README.md](client/README.md).

The Windows app is an Electron shell that loads the client from `app://juryflow` ([desktop/README.md](desktop/README.md)):

```bash
cd desktop && npm install
npm run dev        # Next dev server + Electron
npm run dist:win   # dist/JuryFlow-Setup-1.0.0-x64.exe (NSIS, unsigned)
```

The server address of the installed app is a JSON file next to the executable or in `%APPDATA%\JuryFlow\` (see the desktop README); the server must allow the origin `app://juryflow` (`CORS_ALLOWED_ORIGINS`, allowed by default).

## Tests

Every suite, what it covers, how to run it and the last real results: [docs/testing.md](docs/testing.md). In short:

```bash
./scripts/test.sh                       # server: unit + integration (Testcontainers, Docker must run)
cd client && npm test                   # client: Vitest + React Testing Library
cd desktop && npm test                  # desktop shell: Node's test runner
./scripts/client-e2e.sh                 # full lifecycle in a real browser against a throwaway demo backend
./scripts/client-e2e.sh desktop         # the Electron app against a running backend (see docs/testing.md)
```

CI (`.github/workflows`): `ci.yml` runs the client typecheck, tests and build, the desktop shell tests, the server `./mvnw verify` and a `docker build` of `server/Dockerfile` (no push) on every push and pull request; `desktop-windows.yml` builds the Windows installer on `v*` tags and on demand, then smoke-tests the installed app (silent install, launch, check the window, uninstall) and uploads the installer and a screenshot.

## Prototypes

`prototypes/low-fidelity/` holds the non-functional, greyscale wireframes of the main screens (Next.js static export). See its [README](prototypes/low-fidelity/README.md).

## Documentation

- [API](docs/api.md) and [Domain](docs/domain.md)
- [Architecture](docs/architecture.md) and [diagrams](docs/diagrams/)
- [Deployment](docs/deployment.md)
- [Testing](docs/testing.md)
- [Traceability](docs/traceability.md)
- [Agent / contributor conventions](AGENTS.md) and [Contributing](CONTRIBUTING.md)
