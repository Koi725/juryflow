# JuryFlow client

Next.js (App Router, TypeScript, Tailwind) static export that will be wrapped in Electron for Windows. For now every screen runs on in-memory mock services: state resets when the page is reloaded.

## Run

```bash
cd client
npm install
npm run dev          # http://localhost:3000
npm test             # Vitest + React Testing Library
npm run typecheck
npm run build        # static export in out/
npm start            # serve out/ on http://localhost:3000
```

Screenshots of every screen: `./scripts/capture-client.sh` (from the repository root) writes `client/screenshots/`.

## Demo accounts

All use the password `demo1234`.

| Username | Who | Good for |
| --- | --- | --- |
| `ana` | Student, group with a project in progress | dashboard, project detail, deliverable submission |
| `bruno` | Student without a project | submitting a proposal |
| `carlos` | Professor: supervisor and jury member | proposal and deliverable review, scheduling, session record, grading |
| `marta` | Professor admin (also jury member) | edition and student administration, proposal review |

The sidebar of a development build has an **All screens** link (`/dev/screens/`) that opens each screen as the right demo user. In a production build the page is disabled unless it is built with `NEXT_PUBLIC_DEV_PAGES=true`.

## Mock data

`src/data/common/common-data.ts` fixes "today" at 20 May 2026, so deadlines and the final-submission rule behave the same on every run. The mock data set has 7 projects covering the workflow states: two proposals to evaluate, projects in progress, a final submission waiting for a defence, a scheduled defence, and a defended project waiting for the last jury member's scores.

Things to try:

- As `bruno`: submit a proposal; as `carlos`/`marta`: start its evaluation and approve it with a supervisor; as `bruno`: see the new status and history.
- As `carlos`: acknowledge or comment on the Campus energy dashboard deliverable (supervisor review).
- As `carlos`: schedule the Lab inventory tracker defence (jury of three, conflicts are detected), record the Parking guidance session, grade the Remote lab access portal; the grades update while typing.
- As `carlos`, after submitting the last scores: open Minutes, print it (it prints as a clean A4 page) and close the project.
- As `marta`: change the criteria weights (they must add up to 100), add a milestone, import `public/samples/students-sample.csv` or any `.xlsx`.

## Structure

See [AGENTS.md](../AGENTS.md#client-conventions). In short: `components/<feature>`, `data/<feature>` (mock records and UI copy), `services/<feature>` (interface plus mock implementation), `types/<feature>`, `tailwind/` (tokens and per-feature styles).

## Switching to the real API

`src/services/index.ts` is the only place that builds the services. Write HTTP implementations of the interfaces in `src/services/*/*-service.ts` and return them from `createServices()`; screens and tests do not change. Types for auth, user and edition already match the backend DTOs.
