# Tasks

Completed tasks are the nine merged pull requests of `Koi725/juryflow-dev` (read with `gh pr list`/`gh pr view`) plus the two groups of commits that were made before the first pull request. Dates and times are the commit timestamps in the repository and the PR merge timestamps from GitHub (UTC). **All 84 commits up to `b7a372a` carry timestamps on 2026-11-07, between 15:29 and 20:38 UTC; the release branch adds 3 commits stamped 2026-11-08 16:37:58 UTC (T13).** Nothing in the repository records work before 2026-11-07 (see [gantt/gantt.md](gantt/gantt.md)).

Commit counts per PR are those reported by GitHub (`commits`); the merge commit is not counted. Added/removed lines and files are GitHub's PR figures.
CSV: [data/tasks.csv](data/tasks.csv)

## Completed

| ID | Task | Description (from PR title and commit subjects) | Start | End | Status | Output |
|---|---|---|---|---|---|---|
| T01 | Project scaffold and server foundation | Initial scaffold, Maven skeleton, schema and config, backend foundation and tests, Docker infrastructure, dev scripts, architecture docs (8 commits) | 2026-11-07 15:29 | 2026-11-07 15:29 | done | commits `0963dc5` to `59cf1e4` |
| T02 | Low-fidelity prototype | Prototype Next.js project, screen data, low-fi screens, screenshot capture script and screenshots, prototype docs (6 commits) | 2026-11-07 15:46 | 2026-11-07 15:46 | done | commits `d98806f` to `879a575`; tag `v0.3-low-fi` (`879a575`) |
| T03 | High-fidelity client | Client scaffold, types and mock data, mock service layer, design tokens and UI kit, screens, screenshot scripts and screenshots, docs. 8 commits, +14095/-10 lines, 239 files | 2026-11-07 16:20 | 2026-11-07 16:20 (merged 16:20:35) | done | PR #1 `feature/high-fidelity`, merge `87b89c9`; tag `v0.4-high-fi` |
| T04 | Admin backend | Admin schema migration, shared error handling, user management, courses and editions, milestones, assessment criteria, Excel student import, domain docs. 8 commits, +4795/-34, 88 files | 2026-11-07 16:20 | 2026-11-07 16:20 (merged 16:20:55) | done | PR #2 `feature/backend-admin`, merge `50be36b` |
| T05 | Client API integration and desktop shell | Electron shell, CI workflows, client wired to the server API, API smoke test, refreshed screenshots, docs. 6 commits, +7781/-593, 139 files | 2026-11-07 17:51 | 2026-11-07 17:51 (merged 17:51:37) | done | PR #3 `feature/client-api`, merge `0b4637d` |
| T06 | Project workflow, grading and hardening | Workflow schema and config, error codes and hardening, professors and password policy, workflow and grading, demo profile, workflow and security tests, API docs. 7 commits, +7960/-102, 149 files | 2026-11-07 17:51 | 2026-11-07 17:51 (merged 17:51:52) | done | PR #4 `feature/backend-workflow`, merge `851df8e` |
| T07 | Full API integration and e2e | All features wired to the API, end-to-end test script and screenshots, desktop save dialog, docs. 5 commits, +2614/-294, 147 files | 2026-11-07 18:11 | 2026-11-07 18:11 (merged 18:11:50) | done | PR #5 `feature/client-workflow`, merge `072484e` |
| T08 | Full API integration and 1.0.0 client | Comparison screen and status indicator, simplified e2e and capture, refreshed screenshots, desktop 1.0.0, server image in CI, docs. 6 commits, +1215/-226, 129 files | 2026-11-07 18:50 | 2026-11-07 18:50 (merged 18:50:20) | done | PR #6 `feature/client-workflow`, merge `27d827e` |
| T09 | Deployment, comparison and 1.0.0 server | Criteria lock and health endpoint, trusted proxy handling, production deployment, backup scripts, deployment docs, edition comparison, server 1.0.0, history and password tests, diagrams, traceability and API docs. 10 commits, +2363/-24, 64 files | 2026-11-07 18:11 | 2026-11-07 18:50 (merged 18:50:31) | done | PR #7 `feature/backend-deploy`, merge `dc30d27`; tag `v1.0.0` (`dc30d27`) |
| T10 | Backend polish | Login audit, student own-grade endpoint, supervisor reassignment, edition edit and delete, concurrent defence scheduling test, diagrams and docs. 6 commits, +1751/-31, 46 files | 2026-11-07 20:38 | 2026-11-07 20:38 (merged 20:38:12) | done | PR #8 `feature/backend-polish`, merge `2ffd297` |
| T11 | Client polish | Admin screens and student grade, extended e2e and capture scripts, refreshed screenshots, Windows installer smoke test in CI, docs and testing record. 5 commits, +1679/-71, 164 files | 2026-11-07 20:38 | 2026-11-07 20:38 (merged 20:38:23) | done | PR #9 `feature/client-polish`, merge `b7a372a` |
| T14 | Backend hardening batch | ArchUnit architecture tests (NFR-03), minutes PDF layout test with PDFBox and bottom-anchored signature block (FR-18), login audit retention job with `AUDIT_RETENTION_DAYS` and migration V7 (NFR-06), shared project row lock for supervisor reassignment and defence scheduling with a race test (FR-10, FR-14), JaCoCo report; docs updated. Full `mvn clean verify`: 397 unit + 187 integration passed | 2026-11-08 | 2026-11-08 | in progress: working tree of `feature/backend-hardening`, not committed | `server/`, `docs/`, `docker-compose.yml`, `.env.example`, `deploy/.env.prod.example` (see quality-facts.md) |
| T13 | Release 1.1.0 and desktop test fix | `Fix desktop tests on Node 22` (`7148335`, test script changed to a glob), `Bump version to 1.1.0` (`2810c29`), `Add changelog and update docs` (`0e7ab24`). PR #10 "Release 1.1.0": +68/-29 lines, 16 files, 3 commits. Tag `v1.1.0` on the merge. CI on the merge and the Windows installer smoke test on the tag were seen passing (quality-facts.md section 2.4) | 2026-11-08 16:37 | 2026-11-08 16:38 (merged 16:38:14) | done | PR #10 `feature/release-1.1` into `dev`, merge `675fd1b`; tag `v1.1.0` (not in this worktree) |
| T12 | Report-assets pack | Source material for the final report (this directory) | 2026-11-08 | 2026-11-08 | in progress: files written in the working tree, not committed (version 2 of the pack, 2026-11-08) | `docs/report-assets/` and the corrected `docs/traceability.md` on branch `feature/report-assets` |

Notes:
- T09's first commit (`73cf7ba`) is stamped 18:11, the PR was created at 18:50:28 and merged at 18:50:31.
- T07 and T08 come from the same head branch (`feature/client-workflow`), merged in two PRs.
- All nine PRs target the branch `dev` of `Koi725/juryflow-dev`.

## Planned (not done; dates are indicative and set only for the chart)

No plan, meeting date or schedule exists in the repository. The only given dates are the four course phases. The planned tasks and their windows below were chosen for [gantt/gantt.puml](gantt/gantt.puml) and must be replaced by the author's real plan.

| ID | Task | Description | Start | End | Status | Output |
|---|---|---|---|---|---|---|
| P01 | Weekly supervisor meetings | Recurring meetings with the supervisor (day of the week not known) | 2026-11-09 | 2026-12-18 | planned | none yet |
| P02 | Windows validation | Run the installer and the app on a real Windows machine (no such run is recorded; the CI smoke test passed on a GitHub-hosted runner for `v1.1.0`, see quality-facts.md) | 2026-11-09 | 2026-11-13 | planned | none yet |
| P03 | Report writing | Final report | 2026-11-09 | 2026-12-11 | planned | none yet |
| P04 | Presentation preparation | Slides and rehearsal for the exam-period presentation (its date is not known) | 2026-12-14 | 2026-12-18 | planned | none yet |

Course milestones (given): Phase 1 on 2026-10-16, Phase 2 on 2026-11-06, Phase 3 on 2026-11-20, Phase 4 on 2026-12-18; presentation in the exam period (date not given).
