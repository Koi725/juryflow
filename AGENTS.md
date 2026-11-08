# AGENTS.md

Conventions for anyone (human or tool) working in this repository.

## Project

JuryFlow manages university group projects per course edition, from proposal to jury grading and closing. See [README](README.md), [docs/architecture.md](docs/architecture.md) and [docs/domain.md](docs/domain.md).

## Repository layout

```
juryflow/
  server/       Spring Boot API (Java 21, Maven, Flyway, PostgreSQL)
  client/       Next.js static export: HTTP services for the whole API, mock services for tests and demos
  desktop/      Electron shell (Windows): app://juryflow, runtime config, save dialog, NSIS installer, icon,
                scripts/installed-smoke.mjs (silent install, launch, check, uninstall; used by the Windows workflow)
  deploy/       production compose file and the nginx example (docker-compose.prod.yml, nginx/)
  .github/      CI (tests, server image build) on push/PR; Windows installer + installed-app smoke test on tags
  prototypes/   low-fidelity wireframes (spec for the client screens)
  scripts/      dev-up.sh, dev-down.sh, demo-up.sh, demo-down.sh, test.sh, compose-smoke.sh, package-delivery.sh, db-dump.sh, db-restore.sh,
                client-e2e.sh (browser + desktop e2e, final screenshots), client-api-smoke.sh,
                capture-client.sh, capture-prototype.sh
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
- Run everything with `./scripts/test.sh`. The other suites (client, desktop, browser and desktop e2e) are in [docs/testing.md](docs/testing.md).

## Client conventions

The client lives in `client/` (Next.js static export, wrapped in Electron for Windows). Static export means no API routes, no server actions and no SSR-only code; pages are opened with query parameters (`?id=3`), never dynamic route segments.

```
client/src/
  components/<feature>/   index.ts, <feature>.tsx, <feature>.test.tsx     e.g. components/home/
  data/<feature>/         <feature>-data.ts      mock records only (used by the mock services)
                          <feature>-content.ts   static UI copy (labels, messages, nav)
  services/<feature>/     <feature>-service.ts (interface), mock-<feature>-service.ts, http-<feature>-service.ts, tests
  services/common/        http-client (the only fetch), runtime-config, service-errors (with the server's error code)
  services/index.ts       the ONE place that picks the service implementations
  types/<feature>/        <feature>-types.ts     (auth, user, edition match the backend DTO shapes)
  hooks/                  use-async, use-services, use-query-param, use-health (server connection indicator)
  lib/                    format helpers, dev flags, save-file (browser download or the desktop Save As dialog)
  tailwind/tokens.css     design tokens (colours, radius, shadow, font) - the only place for them
  tailwind/components.css imports every file under tailwind/components/
  tailwind/components/<feature>/<feature>.css                              e.g. tailwind/components/navbar/navbar.css
  app/globals.css         imports tailwind/tokens.css and tailwind/components.css
```

- **Components → services → mock or HTTP implementation.** Components talk to the backend only through services (`useServices()`); they never import `data/<feature>/<feature>-data.ts`, never import a concrete service class and **never call `fetch`**. Only `services/common/http-client.ts` calls `fetch`. Which implementation runs is decided in `services/index.ts` from the runtime config (`DATA_SOURCE` = `mock` | `api`).
- In `api` mode every feature uses its `http-<feature>-service.ts`; there are no mock fallbacks. `docs/api.md` is the contract and the mock follows it (shapes, error codes, deviations), so a change to an endpoint means changing the HTTP service, the mock and the tests together. Test an HTTP service against JSON in the real DTO shape (`test-utils/fake-api.ts`).
- Client types mirror the server DTOs (read `server/src/main/java/**/dto`). Errors become the same `ServiceError` subclasses as in the mock (`mapApiError`) that keep the server's error `code`; a `401` clears the session, a `403 PASSWORD_CHANGE_REQUIRED` opens the password screen, a `429` carries `Retry-After`. Friendly texts for codes live in `data/common/error-content.ts`.
- Differences between the mock and the API are declared as `capabilities` on the service (for example `.xlsx`-only import against the API), and screens adapt to them instead of assuming.
- Administrator features: professors (`users.listAllProfessors/createProfessor/setAdmin`), login activity (`audit.listLogins`), edition edit and delete (`editions.updateEdition/deleteEdition`), supervisor reassignment (`projects.reassignSupervisor`) and a student's own grade (`projects.getMyGrade`). Each has an HTTP service, a mock that follows the same rules and error codes (`EDITION_NOT_EMPTY`, `SUPERVISOR_CHANGE_NOT_ALLOWED`, `GRADE_NOT_AVAILABLE`, `LAST_ADMIN`), and a friendly message in `data/common/error-content.ts`.
- The connection indicator polls `GET /api/health` in `api` mode only (30 s while up, back-off while down). Criteria become read-only when the server reports `locked`, and `CRITERIA_LOCKED` has a friendly message.
- Static UI copy is not mock data: it lives in `data/<feature>/<feature>-content.ts` and components import it from there. No hardcoded text in components.
- No styles inside `.tsx` files beyond class names; component styles live in `tailwind/components/<feature>/` and use the tokens.
- Services return Promises, throw `ServiceError` subclasses (400/401/403/404/409 like the backend) and check authorization themselves; the UI also hides what a role may not do.
- Validation functions are pure and live next to the service; screens call them for instant feedback and the service calls them again.
- Each feature folder exposes its component through `index.ts`.
- Tests: Vitest + React Testing Library. Services have unit tests (state transitions, grade calculation, validation); every screen has render and interaction tests. `next/navigation` is mocked globally in `vitest.setup.ts`.

## Git

Commit style and branching are in [CONTRIBUTING.md](CONTRIBUTING.md). Commits are made by the maintainer, not by tooling.
