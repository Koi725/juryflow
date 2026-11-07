# JuryFlow

Project workflow and jury management system for university group projects.

A project goes through: proposal, evaluation, supervisor assignment, intermediate deliverables, final submission, defence in front of a jury, per-criterion scoring, individual final grades, jury minutes (PDF) and closing. Every action is kept in an audit history. Editions (course + academic year) are isolated but comparable.

Roles are `STUDENT` and `PROFESSOR` (admin is a flag on a professor). Supervisor and jury member are assignments on a project, not roles.

## Status

Backend: Spring Boot, PostgreSQL, token authentication, courses, editions, enrolment, milestones, criteria, students and Excel import. Client: Next.js static export wired to the whole API (mock services remain for tests and offline demos), wrapped in an Electron shell for Windows. The full lifecycle (proposal to closed minutes) is covered by an end-to-end browser test.

## Repository layout

| Path | Content |
| --- | --- |
| `server/` | Spring Boot API (Java 21, Maven) |
| `client/` | Next.js client: mock services, HTTP services for the existing endpoints |
| `desktop/` | Electron shell for Windows (`app://juryflow`, runtime config, NSIS installer) |
| `.github/` | CI workflows |
| `prototypes/` | Low-fidelity prototype of the main screens |
| `scripts/` | Dev helpers: `dev-up.sh`, `dev-down.sh`, `test.sh`, `capture-prototype.sh`, `capture-client.sh`, `client-api-smoke.sh`, `client-e2e.sh` |
| `docs/` | Architecture and domain documentation |

## Quickstart

Requirements: Docker (with Compose).

```bash
cp .env.example .env     # fill in POSTGRES_PASSWORD, ADMIN_USERNAME, ADMIN_PASSWORD
./scripts/dev-up.sh      # builds the server image and starts PostgreSQL + server
```

The server listens on `http://localhost:8080`. On first start, if the `users` table is empty and `ADMIN_USERNAME` / `ADMIN_PASSWORD` are set, an admin professor is created.

```bash
curl -s -X POST localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"<ADMIN_USERNAME>","password":"<ADMIN_PASSWORD>"}'

curl -s localhost:8080/api/me -H 'Authorization: Bearer <token>'
```

Stop with `./scripts/dev-down.sh` (add `--volumes` to also delete the database).

## API (current)

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| POST | `/api/auth/login` | none | Returns a bearer token and the user |
| POST | `/api/auth/logout` | bearer | Revokes the current token |
| GET | `/api/me` | bearer | Current user |

Errors are always JSON: `{timestamp, status, error, message, path, fieldErrors}`.

## Client and desktop app

```bash
cd client && npm install
npm run dev        # http://localhost:3000, mock data, resets on reload
npm run dev:api    # same, against the real API (backend on :8080, sign in as the admin)
```

The client runs on mock services by default and on the real API with `DATA_SOURCE=api` (every feature, no mock fallbacks). `./scripts/client-e2e.sh` runs the whole project lifecycle against a throwaway backend in a real browser. Demo accounts (mock mode, password `demo1234`): `ana`, `bruno`, `carlos`, `marta`. Details: [client/README.md](client/README.md).

The Windows app is an Electron shell that loads the client from `app://juryflow` ([desktop/README.md](desktop/README.md)):

```bash
cd desktop && npm install
npm run dev        # Next dev server + Electron
npm run dist:win   # dist/JuryFlow-Setup-<version>-x64.exe
```

CI (`.github/workflows`): `ci.yml` runs the client typecheck/tests/build, the desktop shell tests and the server `./mvnw verify` on every push and pull request; `desktop-windows.yml` builds the Windows installer on `v*` tags and on demand.

## Tests

```bash
./scripts/test.sh
```

Runs unit tests (JUnit 5 + Mockito) and integration tests (Testcontainers PostgreSQL). Docker must be running. With a local JDK 21 it uses `server/mvnw`; without one it runs Maven in a container.

Client tests: `cd client && npm test`. Desktop shell tests: `cd desktop && npm test`. Real-API tests of the client (docker, throwaway): `./scripts/client-e2e.sh` (full lifecycle in a browser; `desktop` runs the Electron app against the same backend) and `./scripts/client-api-smoke.sh` (admin screens on an empty server).

Directly with Maven: `cd server && ./mvnw test` (unit only) or `./mvnw verify` (unit + integration).

## Prototypes

`prototypes/low-fidelity/` holds the non-functional, greyscale wireframes of the main screens (Next.js static export). See its [README](prototypes/low-fidelity/README.md).

```bash
cd prototypes/low-fidelity && npm install && npm run dev   # http://localhost:3000
./scripts/capture-prototype.sh                              # PNG of every screen in prototypes/low-fidelity/screenshots/
```

## Documentation

- [Architecture](docs/architecture.md)
- [Domain](docs/domain.md)
- [Agent / contributor conventions](AGENTS.md)
- [Contributing](CONTRIBUTING.md)
