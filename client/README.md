# JuryFlow client

Next.js (App Router, TypeScript, Tailwind) static export (version 1.1.0), wrapped in Electron for Windows (see [desktop/](../desktop/README.md)). Screens talk to **services**; a service is either an in-memory mock or an HTTP client for the Spring Boot API. A runtime setting decides which.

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

`DATA_SOURCE` is `mock` (default: tests, offline demos) or `api`. In `api` mode **every** feature goes over HTTP to the Spring Boot server; there are no mock fallbacks and no "mock data" banner.

| Feature | `mock` | `api` |
| --- | --- | --- |
| auth: login, logout, me, change password, forced change | mock | **HTTP** |
| students, enrolment, Excel import | mock | **HTTP** |
| courses, editions, `GET /api/editions/mine`, milestones (with type), criteria (bulk PUT) | mock | **HTTP** |
| professors (supervisor and jury pickers) | mock | **HTTP** (`GET /api/professors`) |
| projects: proposal, evaluation, decision, history | mock | **HTTP** |
| deliverables: real multipart upload, download, review | mock | **HTTP** |
| defences, session record | mock | **HTTP** |
| grading, final grades | mock | **HTTP** |
| minutes, `minutes.pdf` download, closing | mock | **HTTP** |

`docs/api.md` is the contract. The mock services follow it too (same shapes, same error codes), so the screens behave alike in both modes:

- A proposal carries an `editionId`; the candidate list is per edition; `GET /api/projects/mine` is a list and the student's project is the first one that is not `REJECTED`.
- No defence is `null` in the client (the server answers 204).
- A deliverable replaced by the student gets a **new submission id and version**; acting on the old id is a `409 SUPERSEDED`.
- The grading matrix is sent as `{scores}`; the sheet's scale is a fixed 0 to 20 and every score is normalised from its criterion's own scale; `memberGrades` are positional, in jury order.
- Errors keep the server's `code`; `fieldErrors` become inline field errors (`memberIds` shows under the group, `juryIds` under the jury, and so on).

Differences that remain, declared as `capabilities` on the services:

- The importer reads `.xlsx` only (columns `student_number`, `full_name`, `email`, `username`); the mock also reads `.csv` (`students.capabilities.importAccept`).
- The grading **scale** setting is one per edition in the edition screen; the API stores it on every criterion.
- "Active edition": the student's or professor's newest edition from `GET /api/editions/mine`.

Behaviour worth knowing:

- **Final grade.** A student sees "Your final grade" on the project page once the project is closed (`GET /api/projects/{id}/my-grade`), and a note before that.
- **Administration.** Professors (create, grant or revoke admin; not on yourself), login activity (paged), edition edit and delete with a confirmation (a `409 EDITION_NOT_EMPTY` is explained), and supervisor reassignment on the project page (admins open any project from the "Projects in progress" card; only until the defence is scheduled).
- **Connection status.** In `api` mode the top bar shows "Server connected" / "Server unreachable - retrying", from `GET /api/health` (every 30 s while up, back-off to 2 minutes while down). Nothing is shown with mock data.
- **Criteria lock.** After the first submitted jury sheet of an edition the server reports `locked` on the criteria: the editor is read-only with an explanation, and a `409 CRITERIA_LOCKED` answer is explained in plain words. (The mock locks after a sheet is submitted while it runs; its seeded demo sheets predate the rule.)
- **Edition comparison.** Professors open "Edition comparison": pick a course (taken from your own editions), read the editions side by side (students, projects, approval rate, average days to approval, average final grade) and two bar charts (grade distribution, projects by state). Contract: `GET /api/courses/{courseId}/editions/comparison`.
- **Forced password change.** `mustChangePassword` (from login and `/api/me`) or a `403 PASSWORD_CHANGE_REQUIRED` from any call replaces the app with a dedicated "Choose a new password" screen until it is done.
- **Lockout.** A `429` on login shows how long to wait (from `Retry-After`) and keeps the button disabled for that time.
- **Downloads.** Deliverables and `minutes.pdf` are fetched with the bearer token and handed to `lib/save-file.ts`: a browser download in a tab, the native Save As dialog in the desktop app.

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

1. Start the backend (`./scripts/dev-up.sh` from the repository root, with a filled-in `.env`). For a ready-made course use the demo profile: `SPRING_PROFILES_ACTIVE=demo` and `DEMO_PASSWORD=...` (accounts `marta` (admin), `carlos`, `rui`, `sofia`, students `ana`, `bruno`, ...).
2. `cd client && npm run dev:api` and open http://localhost:3000. In development `next dev` proxies `/api` to `http://localhost:8080` (override with `API_PROXY_TARGET`), so the browser needs no CORS.
3. Sign in. Everything a role may do is real: the admin sets up editions and students, students propose and submit, professors evaluate, supervise, sit on juries, grade and close.

A static build talks to the API URL from the configuration directly, so the **server must allow the origin** of the page with CORS (`CORS_ALLOWED_ORIGINS`, default `http://localhost:3000,app://juryflow`; the server exposes `Content-Disposition` and `Retry-After`).

### End-to-end test

`./scripts/client-e2e.sh` runs the whole lifecycle in a real browser against a throwaway stack (docker compose project `juryflow-e2e-client`, demo profile, random credentials in a temp env file, torn down afterwards; the repository's `.env` is never touched):

admin registers and enrols two students, one signs in and is forced to change the password, proposes with the other, a professor evaluates and approves with a supervisor, the student submits an intermediate deliverable, the supervisor comments and acknowledges, the student submits the final one, the supervisor schedules the defence with 3 jury members, the jury records and closes the session, all three grade (the admin then sees the criteria locked, and the server refuses an edit with `CRITERIA_LOCKED`), the minutes PDF is downloaded and checked (`pdftotext` when installed), the project is closed and the edition comparison screen shows the edition. The connection indicator is checked on the way. Screenshots of every step go to `client/screenshots/e2e/`.

Sub-commands: `up` (only the backend), `run` (build, serve and test against a running backend), `desktop` (the Electron app, see [desktop/README.md](../desktop/README.md)), `capture` (the final screenshots of every screen, 1440x900, into `client/screenshots/final/`), `down`. `BACKEND_DIR=<other checkout>` starts the backend from another checkout of the repository (to test against a backend branch that is not merged here yet). The comparison step is skipped, with a message, when the backend has no comparison endpoint.

`./scripts/client-api-smoke.sh` is the older, shorter check of the admin screens on an empty server (course, edition, milestones, criteria, student import); screenshots in `client/screenshots/api-smoke/`.

### Security notes

- The session token lives in memory only; after a restart or a page reload the user signs in again (navigate with the sidebar, not by typing URLs). A `401` from the server clears the session and sends the user to the sign-in screen.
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

## Look and feel

The interface is a design system (tokens in `src/tailwind/tokens.css`, shared pieces in `components/ui`) with a light and a dark theme, motion, loading feedback and a guidance layer. None of it changes what a screen does.

- **Themes.** Light and dark, both AA-contrast (every text and background pair is at least 4.5:1). The top-bar button cycles *system, light, dark*; with no choice the app follows the operating system, and a choice is remembered in `localStorage` (`juryflow.theme`).
- **Motion** uses the `motion` library: page transitions, staggered cards, lists and table rows, animated modals, drawers and dropdowns, press and hover on buttons, animated badges and project stepper, count-up KPI numbers and animated charts. `prefers-reduced-motion` is honoured everywhere (`MotionConfig reducedMotion="user"` plus a CSS rule that removes animations and transitions).
- **Loading and feedback.** A branded splash on start, a skeleton in the shape of the screen on every data screen, a spinner on every async button, a progress bar on deliverable uploads (the browser's `fetch` reports no progress, so the bar eases towards 90% and completes with the request), toasts for outcomes (`useToast`, or `Notify` in a screen: a toast in the app, an inline alert where there is no toast region), and an animated connection indicator.
- **Navigation.** Icons from `lucide-react`, a collapsible sidebar (remembered) with an animated active marker and arrow-key navigation, a breadcrumb above every page, and a command palette on **Ctrl+K** / **Cmd+K** that lists the screens the role can open plus a few actions.
- **Guidance.** A first-run guided tour per role (student, professor, administrator), remembered per user and restartable from the **Help** menu; a workflow stepper and a "What happens next" card on the project page; tooltips on every status badge and info tips (the (i) button) on non-obvious rules; a help panel (the **?** in the Help menu, or **F1**) with the current screen's purpose, steps and a glossary; empty states that say why they are empty and what to do next. All the text is in `src/data/<feature>/*-content.ts` (`tour`, `help`, `status-badge`, `project-detail/workflow-content.ts`).
- **Keyboard.** Visible focus rings, a skip link, a focus trap and Escape in dialogs, drawers, the palette and the tour, arrow keys in menus.

Automated runs (tests, screenshots, the e2e scripts) switch the first-run tour off with `localStorage["juryflow.tour.disabled"] = "1"`.

### Screenshots of the redesign

`scripts/capture-redesign.mjs` saves every screen, in the light and the dark theme, into `screenshots/redesign/light` and `screenshots/redesign/dark`, plus the command palette, help panel, help menu, tooltips, a toast, the tour and the failed sign-in:

```bash
NEXT_PUBLIC_DEV_PAGES=true npm run build
npx serve out -l 3100 &          # mock mode, any free port
BASE_URL=http://localhost:3100 node scripts/capture-redesign.mjs
```

## Structure

See [AGENTS.md](../AGENTS.md#client-conventions). In short: `components/<feature>`, `data/<feature>` (mock records and UI copy), `services/<feature>` (interface, mock and HTTP implementation), `types/<feature>`, `tailwind/` (tokens and per-feature styles). Only `services/common/http-client.ts` calls `fetch`.
