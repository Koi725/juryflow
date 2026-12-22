# Architecture facts

> **Note (version 1.2.0):** these facts were recorded for version 1.1.0, when the client was a Next.js app inside Electron. In 1.2.0 the client is a JavaFX desktop app (`client-fx/`) and the old client and Electron shell were removed. See [javafx-changes.md](javafx-changes.md) for what changed and the README for current test results.


Everything here was read from the repository or counted with `grep`, `find`, `wc`. Version 3 (2026-11-08): server figures are those of the working tree on branch `feature/backend-hardening` (base `d8e2046`, hardening batch not committed); client and desktop figures are unchanged from version 2. Line counts are raw `wc -l` of the files named, comments and blank lines included.

## 1. Stack with exact versions

| Layer | Component | Version | Source |
|---|---|---|---|
| Server | Java | 21 | `server/pom.xml` (`java.version`) |
| Server | Spring Boot (parent) | 4.1.2 | `server/pom.xml` |
| Server | Spring starters | webmvc, validation, data-jpa, security, flyway (versions managed by the parent) | `server/pom.xml` |
| Server | Flyway PostgreSQL module | managed by the parent | `server/pom.xml` |
| Server | Apache POI (poi-ooxml, Excel import) | 5.4.1 | `server/pom.xml` |
| Server | OpenPDF (minutes PDF) | 2.0.3 | `server/pom.xml` |
| Server (test) | Apache PDFBox (minutes PDF layout tests) | 3.0.4 | `server/pom.xml` |
| Server (test) | ArchUnit (`archunit-junit5`) | 1.4.1 | `server/pom.xml` |
| Server (build) | JaCoCo Maven plugin (coverage report only, no gate) | 0.8.13 | `server/pom.xml` |
| Server (test) | Testcontainers (junit-jupiter, postgresql), spring-boot-testcontainers, spring-boot-starter-test and -security-test, -webmvc-test | managed by the parent | `server/pom.xml` |
| Server | Maven (wrapper) | 3.9.11 | `server/.mvn/wrapper/maven-wrapper.properties` |
| Server | Artifact | `pt.ua.juryflow:juryflow-server:1.0.0` | `server/pom.xml` |
| Database | PostgreSQL image | `postgres:17-alpine` | `docker-compose.yml`, `deploy/docker-compose.prod.yml` |
| Server image | Build / runtime base images | `maven:3.9-eclipse-temurin-21` / `eclipse-temurin:21-jre-alpine` (non-root user `juryflow`, `HEALTHCHECK`) | `server/Dockerfile` |
| Client | Next.js | 16.4.5 (locked; `^16.4.5` in package.json) | `client/package-lock.json` |
| Client | React / React DOM | 19.3.1 | lock file |
| Client | TypeScript | 7.0.2 | lock file |
| Client | Tailwind CSS (+ `@tailwindcss/postcss`) | 4.3.5 | lock file |
| Client | read-excel-file / write-excel-file | 9.3.14 / 4.1.1 | lock file |
| Client (test) | Vitest | 5.1.0 | lock file |
| Client (test) | React Testing Library / user-event / jest-dom | 16.3.3 / 14.6.8 / 7.0.1 | lock file |
| Client (test) | jsdom / Playwright | 31.0.0 / 1.65.0 | lock file |
| Client (test) | `@vitejs/plugin-react` / serve / postcss | 6.2.1 / 14.2.7 / 8.5.32 | lock file |
| Client | `@types/node`, `@types/react`, `@types/react-dom` | 26.6.6, 19.3.0, 19.3.0 | lock file |
| Desktop | Electron | 45.2.3 | `desktop/package-lock.json` |
| Desktop | electron-builder (Windows x64 NSIS) | 26.18.0 | lock file |
| Desktop / client | package versions | `juryflow-client` 1.0.0, `juryflow-desktop` 1.0.0 | package.json files |
| CI | Node (CI jobs) / Java (CI) | 22 / 21 | `.github/workflows/*.yml` |
| CI | Runners | `ubuntu-latest`, `windows-latest` | workflows |
| Local machine used for this pack | Node | v26.13.0 | `node -v`; no JDK installed (`java` not found), so no Java command was run |

## 2. Modules

### Repository

| Directory | Content |
|---|---|
| `server/` | Spring Boot API |
| `client/` | Next.js static export (mock and HTTP services) |
| `desktop/` | Electron shell for Windows |
| `deploy/` | Production compose file, `.env.prod.example`, nginx example |
| `prototypes/` | Low-fidelity prototype |
| `scripts/` | dev, test, backup/restore, e2e, capture scripts |
| `docs/` | api, domain, architecture, deployment, testing, traceability, diagrams |
| `.github/workflows/` | `ci.yml`, `desktop-windows.yml` |

### Server packages (`server/src/main/java/pt/ua/juryflow/`), counts by `find`/`wc`

| Module | Controller endpoints | Java files | Lines |
|---|---|---|---|
| (root) `JuryFlowApplication` | 0 | 1 | 14 |
| audit | 1 | 8 | 289 |
| auth | 2 | 18 | 703 |
| common | 0 | 17 | 463 |
| criterion | 5 | 8 | 426 |
| defence | 7 | 16 | 923 |
| deliverable | 7 | 16 | 871 |
| demo | 0 | 2 | 207 |
| edition | 14 | 20 | 929 |
| grading | 5 | 16 | 839 |
| health | 1 | 1 | 46 |
| importer | 1 | 9 | 451 |
| milestone | 4 | 7 | 326 |
| minutes | 3 | 4 | 415 |
| project | 11 | 25 | 1308 |
| user | 10 | 18 | 748 |
| **Total** | **71** | **186** | **8958** |

Notes: "endpoints" counts `@GetMapping/@PostMapping/@PutMapping/@DeleteMapping` annotations in `*Controller.java` (71); the `GET /api/me` and `POST /api/me/password` routes are counted under `user`, `GET /api/projects/{id}/my-grade` under `grading`, `POST /api/projects/{id}/close` under `minutes`. Test code: 70 test classes with tests (40 `*Test`, 30 `*IT`) plus 3 shared base classes, 8429 lines in 76 files under `server/src/test/java`.

### Client (`client/src/`, non-test files)

| Folder | Files | Lines |
|---|---|---|
| components (one folder per screen, 22 folders incl. `ui`, `app-shell`, `status-badge`) | 49 | 3648 |
| services (auth, audit, defence, deliverable, edition, grading, health, minutes, project, student, user, common) | 54 | 3672 |
| types | 34 | 754 |
| data (mock records and static UI copy) | 35 | 1076 |
| tailwind (tokens and component CSS) | 22 | 668 |
| app (Next.js routes) | 27 | 246 |
| hooks / lib | 4 / 3 | 98 / 62 |
| Test files (`*.test.ts(x)`) | 51 | 4685 |
| Routes (`page.tsx`) | 21 | - |

### Desktop (`desktop/src`, `scripts`, `test`)

19 files, 1164 lines: `desktop/src` 9 files (`app-protocol`, `csp`, `e2e`, `main`, `navigation`, `preload`, `runtime-config`, `save-file`, `smoke`, all `.cjs`), `desktop/scripts` 5 files (`dev.cjs`, `e2e.cjs`, `installed-smoke.mjs`, `make-icon.cjs`, `smoke.cjs`), `desktop/test` 5 files.

## 3. Data model counts

| Item | Count | How counted |
|---|---|---|
| JPA entities (`@Entity` classes) | 20 | `grep -l "^@Entity"` in `server/src/main/java`: AuthEvent, AuthToken, Course, Criterion, Defence, DefenceJuryMember, DefenceSession, Deliverable, DeliverableFile, DeliverableReview, Edition, EditionEnrolment, FinalGrade, Grade, JurySubmission, Milestone, Project, ProjectEvent, ProjectMember, User |
| Database tables | 23 | `CREATE TABLE` statements in the migrations: users, auth_tokens, courses, editions, edition_students, milestones, criteria, projects, project_members, project_events, deliverables, deliverable_reviews, defences, defence_jury, defence_sessions, session_attendance, session_times, session_behaviour, grades, jury_submissions, final_grades, final_grade_members, auth_events |
| Flyway migrations | 7 | `V1__create_core_schema` (48 lines), `V2__admin_catalogue` (46), `V3__password_policy_and_milestone_type` (7), `V4__project_workflow` (234), `V5__criteria_lock` (30), `V6__login_audit` (19), `V7__audit_retention` (17: delete allowed on `auth_events` only inside a transaction that set `juryflow.audit_purge`) |
| Triggers | 5 active (6 `CREATE TRIGGER` statements) | V4 3, V5 1, V6 1, V7 1; V7 drops the V6 trigger `trg_auth_events_append_only` and creates it again with a new function |
| Indexes created by migrations | 16 | `CREATE [UNIQUE] INDEX` (includes partial unique indexes such as `uq_project_members_active_student`) |
| Endpoints | 71 | controller mappings |
| Workflow states / allowed transitions | 12 / 12 | `docs/domain.md` |
| Error codes in api.md | 34 rows in the error table (the 503 health row has no `code`) | `docs/api.md` |

## 4. Security measures in place (from code and docs)

| Measure | Where documented / implemented |
|---|---|
| Passwords hashed with BCrypt; 8 to 72 characters | `docs/domain.md`; test `PasswordStorageIT` |
| Opaque bearer tokens: 32 random bytes (`SecureRandom`), Base64url; only the SHA-256 hash stored; lifetime `TOKEN_TTL` (default 8 h); revoked on logout; expired/revoked tokens deleted by a scheduled job (03:17 daily) | `docs/architecture.md`, `docs/domain.md` |
| Same 401 message for unknown user, wrong password, inactive user | `docs/architecture.md` |
| Authorization in the service layer (`AccessGuard`, `ProjectPolicy`), role then relationship, before any lookup | `docs/domain.md`, `AGENTS.md` |
| Input validation with `jakarta.validation` on DTO records | `AGENTS.md`, `RequestValidationTest` |
| Login rate limiting: 5 per username, 20 per client address per 15 minutes, in memory; `429` with `Retry-After` | `docs/domain.md` (`application.yml` defaults) |
| Trusted-proxy handling for `X-Forwarded-For` (`TRUSTED_PROXIES`, default none) | `docs/api.md`, `TrustedProxyIT` |
| Forced password change for accounts created by someone else | `docs/domain.md`, `SecurityHardeningIT` |
| CORS limited to `CORS_ALLOWED_ORIGINS` (default `http://localhost:3000,app://juryflow`); no cookies | `docs/domain.md`, `CorsConfigIT` |
| Upload checks: `.pdf`/`.zip`, content signature, 25 MB limit, stored name stripped of path, content type from extension, `Content-Disposition: attachment` and `X-Content-Type-Options: nosniff` on downloads | `docs/domain.md`, `DeliverableController`, `DeliverableAccessIT` |
| Import limits: `.xlsx`, 500 rows, 2 MB; initial passwords random, shown once | `docs/domain.md` |
| Append-only audit: `project_events` and `auth_events` (triggers), immutable `final_grades`, criteria lock trigger; `auth_events` rows older than `AUDIT_RETENTION_DAYS` (default 365) are purged by a daily job, the only deletion the trigger allows | migrations V4 to V7, `HistoryImmutabilityIT`, `LoginAuditIT`, `AuditRetentionIT` |
| Supervisor reassignment and defence scheduling take the same project row lock (`SELECT ... FOR UPDATE`) | `ProjectAccess.loadForUpdate`, `SupervisorSchedulingRaceIT` |
| Layering enforced by ArchUnit tests (controllers do not use repositories, services do not use controllers, controllers do not expose entities, cycles pinned) | `ArchitectureTest`, `docs/domain.md` "Architecture rules" |
| Public endpoints only login and `GET /api/health`; no actuator exposed | `docs/api.md`, `HealthIT.noActuatorEndpointIsExposed` |
| Errors as JSON with stable codes; unexpected errors give a generic 500, details only in the log | `docs/api.md` |
| Configuration through environment variables, no credentials in code | `AGENTS.md`, `.env.example` |
| Desktop: context isolation, no Node integration, sandbox, strict CSP built per launch, no remote content, external links open in the system browser, minimal preload | `docs/architecture.md`, `desktop/test` |
| TLS terminated by nginx (TLS 1.2 and 1.3, HSTS header) in the example config; the server port is bound to `127.0.0.1` in the production compose file | `deploy/nginx/juryflow.conf.example`, `deploy/docker-compose.prod.yml` |
| Server container runs as a non-root user | `server/Dockerfile` |

## 5. Deployment components

| Component | Description | File |
|---|---|---|
| `db` | PostgreSQL 17 (alpine), named volume `juryflow-db-data`, healthcheck, `restart: unless-stopped` | `deploy/docker-compose.prod.yml`, `docker-compose.yml` |
| `server` | Spring Boot image built from `server/Dockerfile`; healthcheck on `GET /api/health`; published only on `127.0.0.1:${SERVER_PORT:-8080}` in production | same |
| nginx | On the host (not in the compose file); example vhost with TLS and `client_max_body_size 27m`, proxy to `127.0.0.1:8080` | `deploy/nginx/juryflow.conf.example` |
| Desktop client | Windows x64 NSIS installer built by electron-builder (version 1.0.0, not code-signed per README) | `desktop/`, `.github/workflows/desktop-windows.yml` |
| Environment | Variables listed in `.env.example` (19, including `AUDIT_RETENTION_DAYS`) and `deploy/.env.prod.example` | those files |
| Backup | `scripts/db-dump.sh`, `scripts/db-restore.sh` | `scripts/` |
| Resource limits | "roughly 1.2 GB: server 768 MB, database 384 MB" | `docs/deployment.md` |
| CI | `ci.yml` (client, desktop unit, server `mvn verify`, server image build without push); `desktop-windows.yml` (Windows installer + smoke test) | `.github/workflows/` |
| Diagrams | 8 PlantUML diagrams (use cases, domain, workflow, 3 activity diagrams, architecture, deployment) with `.svg` and `.png` | `docs/diagrams/` |
