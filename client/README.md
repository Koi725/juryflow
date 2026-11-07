# JuryFlow client

Next.js (App Router, TypeScript, Tailwind) static export, wrapped in Electron for Windows (see [desktop/](../desktop/README.md)). Screens talk to **services**; a service is either an in-memory mock or an HTTP client for the Spring Boot API. A runtime setting decides which.

## Run

```bash
cd client
npm install
npm run dev          # http://localhost:3000, mock data (state resets on reload)
npm run dev:api      # same, but the real API (see "Running against the API")
npm test             # Vitest + React Testing Library
npm run typecheck
npm run build        # static export in out/
npm start            # serve out/
```

## Data sources

`DATA_SOURCE` is `mock` (default) or `api`.

| Feature | `mock` | `api` |
| --- | --- | --- |
| auth: login, logout, me, change password | mock | **HTTP** |
| students: list/filter/page, register, deactivate/reactivate | mock | **HTTP** |
| enrolment of students in an edition | mock | **HTTP** |
| Excel import (dry run, commit, one-time passwords) | mock | **HTTP** |
| courses and editions | mock | **HTTP** |
| milestones | mock | **HTTP** |
| criteria (bulk PUT) | mock | **HTTP** |
| professor list, projects, deliverables, defences, grading, minutes | mock | **mock** (no endpoints yet) |

The last row is also listed in `src/services/index.ts` (`MOCK_ONLY_FEATURES`). It stays on the mock in both modes and has its own mock editions and users, so in `api` mode those screens show demo data and their permissions follow the mock accounts, not the real ones. When the server gets an endpoint, add an `Http<Feature>Service` and return it from `createServices()`; screens and tests do not change.

What the API cannot do yet, and how the client copes (`editions.capabilities`, `students.capabilities`):

- No milestone **type** (final submission): the type column and select are hidden, all milestones are intermediate.
- No cross-edition **comparison** figures: the editions table shows course and year only.
- No "active edition": the newest edition is used where the app needs one.
- Grading **scale** is per criterion on the server; the client edits one scale per edition and writes it to every criterion.
- The importer reads `.xlsx` only (columns `student_number`, `full_name`, `email`, `username`); the mock also reads `.csv`.
- Almost every endpoint is **admin-only**: sign in as the admin professor to use the real screens.

## Runtime configuration

Resolved synchronously at startup, later layers win:

1. defaults: `dataSource: "mock"`; `apiBaseUrl: ""` in `next dev` (same origin, proxied) and `http://localhost:8080` in a build
2. build-time variables `NEXT_PUBLIC_DATA_SOURCE` and `NEXT_PUBLIC_API_URL`
3. `window.juryflow.config`, injected by the Electron preload from a JSON file (see the desktop README): one build can point to local, staging or production servers without rebuilding

| Key | Meaning |
| --- | --- |
| `dataSource` | `mock` or `api` |
| `apiBaseUrl` | server origin without trailing slash; empty means same origin |
| `requestTimeoutMs` | request timeout, at least 1000 (default 15000) |

## Running against the API

1. Start the backend (`./scripts/dev-up.sh` from the repository root, with a filled-in `.env` that has `ADMIN_USERNAME` / `ADMIN_PASSWORD`).
2. `cd client && npm run dev:api` and open http://localhost:3000. In development `next dev` proxies `/api` to `http://localhost:8080` (override with `API_PROXY_TARGET`), so the browser needs no CORS.
3. Sign in with the admin account. Create a course, an edition, milestones and criteria, register or import students.

A static build talks to the API URL from the configuration directly, so the **server must allow the origin** of the page (`app://juryflow` for the desktop app) with CORS.

`./scripts/client-api-smoke.sh` does all of this against a throwaway stack (docker compose project `juryflow-smoke-client`, random credentials, torn down afterwards) with Playwright and saves screenshots to `client/screenshots/api-smoke/`.

### Security notes

- The session token lives in memory only; after a restart the user signs in again. A `401` from the server clears the session and sends the user to the sign-in screen.
- After a committed import the server returns each new account's initial password **once**. The screen says so, and offers copy and CSV download; closing the panel discards them.

## Demo accounts (mock mode)

All use the password `demo1234`.

| Username | Who | Good for |
| --- | --- | --- |
| `ana` | Student, group with a project in progress | dashboard, project detail, deliverable submission |
| `bruno` | Student without a project | submitting a proposal |
| `carlos` | Professor: supervisor and jury member | proposal and deliverable review, scheduling, session record, grading |
| `marta` | Professor admin (also jury member) | edition and student administration, proposal review |

The sidebar of a development build has an **All screens** link (`/dev/screens/`) that opens each screen as the right demo user (`?demo=<username>`). A production build disables the page unless it is built with `NEXT_PUBLIC_DEV_PAGES=true`.

## Mock data

`src/data/common/common-data.ts` fixes "today" at **20 May 2027**, inside the 2026/2027 edition, so deadlines and the final-submission rule behave the same on every run. The data set has 7 projects covering the workflow states. Things to try:

- As `bruno`: submit a proposal; as `carlos` or `marta`: start its evaluation and approve it with a supervisor; as `bruno`: see the new status and history.
- As `carlos`: acknowledge or comment on the Campus energy dashboard deliverable.
- As `carlos`: schedule the Lab inventory tracker defence, record the Parking guidance session, grade the Remote lab access portal (grades update while typing), then open Minutes, print and close the project.
- As `marta`: change criteria weights (they must add up to 100), add a milestone, import `public/samples/students-sample.csv`.

## Structure

See [AGENTS.md](../AGENTS.md#client-conventions). In short: `components/<feature>`, `data/<feature>` (mock records and UI copy), `services/<feature>` (interface, mock and HTTP implementation), `types/<feature>`, `tailwind/` (tokens and per-feature styles). Only `services/common/http-client.ts` calls `fetch`.
