# Quality facts (material for the critical-analysis chapter)

> **Note (version 1.2.0):** these facts were recorded for version 1.1.0, when the client was a Next.js app inside Electron. In 1.2.0 the client is a JavaFX desktop app (`client-fx/`) and the old client and Electron shell were removed. See [javafx-changes.md](javafx-changes.md) for what changed and the README for current test results.


Facts only. Each item names where it comes from. Version 3 of this file (2026-11-08): server test figures and coverage are from the full `mvn clean verify` of the hardening batch (branch `feature/backend-hardening`, base `d8e2046`, changes not yet committed); the CI section covers the fix and the first Windows smoke run; the limitation list follows the updated `docs/traceability.md`.

## 1. Test totals and coverage

### 1.1 Totals

| Suite | Result | Where it comes from |
|---|---|---|
| Server unit tests | **397 passed**, 0 failed, 0 errors, 0 skipped (40 classes) | `mvn -B clean verify` in `maven:3.9-eclipse-temurin-21`, 2026-11-08, hardening batch |
| Server integration tests | **187 passed**, 0 failed, 0 errors, 0 skipped (30 classes, Testcontainers PostgreSQL 17) | same run, `BUILD SUCCESS` in 01:46 min |
| Server total | 584 | same run |
| Server before the batch | 381 unit + 178 integration = 559 | re-run at `b7a372a`, 2026-11-08 |
| Client tests | 416 passed in 51 files; typecheck no errors; build 23 pages | `docs/testing.md` (2026-11-07), not re-run |
| Desktop shell tests | 25 passed | `docs/testing.md`; also 25 passed with the glob form in a `node:22` container on 2026-11-08, see section 2 |
| Browser e2e / desktop e2e / admin smoke | passed (38 + 3 / 14 screenshots) | `docs/testing.md`, not re-run |

`docs/testing.md` records 347 unit and 148 integration server tests. Those figures are exact for the tree at `3cb5078` (it does not contain the backend-polish merge) and stale for later trees. The breakdown (annotated methods, parameterized executions, the 7 ArchUnit rules) is in [tests.md](tests.md) sections 3 and 4 and [data/server-test-counts.csv](data/server-test-counts.csv).

### 1.2 Server coverage (JaCoCo 0.8.13, report only, no gate)

Measured in the same full verify: one `jacoco.exec` collects the surefire and failsafe runs (unit and integration tests together); the report is `server/target/site/jacoco/` (not committed). It covers `server/src/main` only. Feature package = the first package under `pt.ua.juryflow` (sub-packages such as `dto` are included); counts are JaCoCo's lines and branches (bytecode branches of `if`/`switch`). CSV: [data/coverage.csv](data/coverage.csv) (also instruction and method coverage).

| Feature package | Lines covered / total | Line % | Branches covered / total | Branch % | Instruction % |
|---|---|---|---|---|---|
| `(root)` (`JuryFlowApplication`) | 1 / 3 | 33.3 | 0 / 0 | - | 37.5 |
| `audit` | 69 / 69 | 100.0 | 13 / 14 | 92.9 | 99.4 |
| `auth` | 212 / 219 | 96.8 | 71 / 80 | 88.8 | 97.5 |
| `common` | 120 / 131 | 91.6 | 5 / 6 | 83.3 | 88.9 |
| `criterion` | 126 / 127 | 99.2 | 42 / 50 | 84.0 | 97.1 |
| `defence` | 269 / 290 | 92.8 | 93 / 113 | 82.3 | 93.0 |
| `deliverable` | 228 / 235 | 97.0 | 69 / 78 | 88.5 | 97.5 |
| `demo` | 79 / 79 | 100.0 | 8 / 8 | 100.0 | 100.0 |
| `edition` | 260 / 263 | 98.9 | 61 / 70 | 87.1 | 98.8 |
| `grading` | 284 / 291 | 97.6 | 86 / 98 | 87.8 | 97.4 |
| `health` | 12 / 12 | 100.0 | 8 / 8 | 100.0 | 100.0 |
| `importer` | 177 / 181 | 97.8 | 102 / 114 | 89.5 | 98.5 |
| `milestone` | 88 / 92 | 95.7 | 28 / 36 | 77.8 | 93.2 |
| `minutes` | 187 / 191 | 97.9 | 34 / 44 | 77.3 | 97.8 |
| `project` | 391 / 398 | 98.2 | 162 / 184 | 88.0 | 98.0 |
| `user` | 196 / 200 | 98.0 | 52 / 58 | 89.7 | 97.1 |
| **All server code** | 2699 / 2781 | 97.1 | 834 / 961 | 86.8 | 96.9 |

Facts about the figures: the 82 uncovered lines and 127 uncovered branches are spread over the packages; the lowest branch coverage is in `minutes` (77.3 %) and `milestone` (77.8 %), the lowest line coverage in `(root)` (3 lines, the `main` method that tests do not run) and `common` (91.6 %). Line and branch coverage say which code the tests execute, not whether the assertions are good. No coverage gate exists in the build.

## 2. Continuous integration (read with `gh`, repository `Koi725/juryflow-dev`)

### 2.1 Before the fix (2026-11-07, tree up to `b7a372a`)

| Fact | Value |
|---|---|
| Runs listed (`gh run list --limit 50`) | 23, between 17:51 and 20:38 UTC |
| Conclusions | CI: 18 failure, 4 cancelled, 0 success. Desktop (Windows installer and smoke test): 1 failure (tag `v1.0.0`, run 42403286843) |
| Latest run (`dev`, `b7a372a`, run 42412023989) | `Server image` success, `Server (mvn verify)` success, `Client (typecheck, tests, build)` success, `Desktop shell (unit tests)` **failure** at step `npm test` |
| Pattern | In every CI run that finished, the server, client and image jobs succeeded and the desktop unit-test job failed |

### 2.2 Root cause of the desktop failure

- The script in `desktop/package.json` at `b7a372a` is `"test": "node --test test/"`.
- GitHub log (CI job and the Windows job `windows-installer`, step `Build the Windows installer`, which runs `npm test` first): `Cannot find module '<workspace>/desktop/test'`, `# tests 1`, `# pass 0`, `# fail 1`. CI uses Node 22 (`node-version: 22` in both workflows).
- Reproduced on 2026-11-08 in a `node:22` container (Node v22.23.4) with the `desktop/` folder mounted read-only: `node --test test/` prints `Error: Cannot find module '/d/test'`, 1 test, 0 pass, 1 fail; `node --test "test/**/*.test.cjs"` runs 25 tests, 25 pass.
- Not determined: why the same command passes on the maintainer's machine (`docs/testing.md` records 25 passing but not the Node version). The local Node here is v26.13.0 and its output was not inspected.
- The failure stopped the Windows job before electron-builder, so the installer was not built and the installed-app smoke step did not run on `v1.0.0`.

### 2.3 The fix on branch `feature/release-1.1`

| Item | Value |
|---|---|
| Commit `7148335` "Fix desktop tests on Node 22" (2026-11-08 16:37:58 UTC) | changes the script to `"test": "node --test \"test/**/*.test.cjs\""` (4 files: `desktop/package.json`, `package-lock.json`, `README.md`, a comment in `scripts/installed-smoke.mjs`; the last three only carry the version 1.1.0) |
| Commits `2810c29` (bump version to 1.1.0) and `0e7ab24` (changelog and docs) | same branch, same timestamp |
| PR #10 "Release 1.1.0" | merged 2026-11-08 16:38:14 UTC, merge commit `675fd1b`, into `dev` |
| Tag `v1.1.0` | created 2026-11-08 16:38:16 UTC on `675fd1b` |
| In the worktree of the hardening branch (base `d8e2046`, which contains merge `675fd1b`) | the fix is present (`desktop/package.json` has the glob form) |

### 2.4 Runs after the fix (observed 2026-11-08, 16:42 to 16:44 UTC)

| Run | Ref | Result seen |
|---|---|---|
| CI, push and pull request | `feature/release-1.1` (`0e7ab24`) | completed, success (2 runs) |
| CI, push | `dev`, `staging`, tag `v1.1.0` (`675fd1b`) | completed, success (3 runs); for `staging` and `v1.1.0` all four jobs (server image, `mvn verify`, client, desktop unit tests) are success |
| Desktop (Windows installer and smoke test), run 42500907232 | tag `v1.1.0` (`675fd1b`), `windows-latest` | completed, **success** at 16:42:54 UTC. Steps 1 to 8 success. The `Build the Windows installer` step ran `npm test` (log shows the desktop tests `ok`) and electron-builder; the smoke step log shows: installer `JuryFlow-Setup-1.1.0-x64.exe` run with `/S` into a temp folder, then `{"url":"app://juryflow/","origin":"app://juryflow","heading":"JuryFlow","username":true,"password":true,"bridge":true}`, a screenshot written, the uninstaller run with `/S`, `uninstalled`, `installed-smoke passed` |

This is the first run of the installed-app smoke test on GitHub. It ran on a GitHub-hosted Windows runner. The log also contains one line `GPU process exited unexpectedly: exit_code=1` before the uninstall; the step still ended with `installed-smoke passed`. The repository holds no record of the installer being run on a physical Windows machine.

## 3. Known limitations and open gaps (updated `docs/traceability.md`)

1. No automated test of TLS, compose files, backup and restore, and no automated dependency or vulnerability scan (NFR-05, NFR-07); verified by hand. CI builds the server image (`docker build`, no push) only. `deploy/docker-compose.prod.yml` lists the server environment variables one by one and does not yet pass `AUDIT_RETENTION_DAYS` (that file was outside the files this batch could edit), so in production the default of 365 days applies until the line is added.
2. Only login attempts and project history are audited; reads and other administrative changes (user and edition edits) are not (NFR-06).
3. Windows: the installer is not code-signed (README), has not been run on a physical Windows machine (no record), and the packaged app has no automated end-to-end test against a real server (NFR-01). The CI Windows job and smoke test passed on `v1.1.0` (section 2.4).
4. The minutes PDF layout is checked by PDFBox text positions (page size, order, vertical positions, margins), not by comparing rendered pixels (FR-18).
5. Feature packages are not cycle-free: two documented groups remain (`audit`/`auth`/`common`/`user`; `criterion`/`defence`/`deliverable`/`edition`/`grading`/`milestone`/`project`), pinned by `ArchitectureTest` so no new cycle can be added (NFR-03).
6. Concurrency tests use a few parallel requests per case, not a stress run (FR-14, FR-10).
7. Login rate limit state is in memory: lost on restart and not shared between server instances (`docs/domain.md`).
8. The partial unique index "one active project per student and edition" is tested through the API, not by a direct insert (NFR-04).
9. Deadline checks use the server clock only (FR-13).
10. History does not record session saves or score drafts (FR-21).
11. Mock and HTTP client services are tested separately; no single suite runs against both (`docs/testing.md`).
12. The audit purge relies on a session setting (`juryflow.audit_purge`) that any database session with the right to delete could also set; the trigger protects against application bugs and accidental deletes, not against a database administrator.

Closed in the hardening batch (2026-11-08): ArchUnit architecture tests (was NFR-03, not covered); the minutes PDF layout test (was FR-18, partial); login audit retention with a purge job (was NFR-06 gap); the supervisor reassignment versus defence scheduling race (was FR-10 gap).

Closed in the client check of 2026-11-08: admin screens for professors and the login audit, edition update and delete, the criteria-lock UI, supervisor reassignment, the student's own grade, the edition comparison screen, and the client wiring of every service to the API (checked in `client/src`, 2026-11-08).

## 4. Verified only manually, partly, or not at all

| Item | Status | Source |
|---|---|---|
| Windows installer (NSIS): silent install, launch, uninstall | Ran on a GitHub-hosted Windows runner on `v1.1.0` (section 2.4), passed. Not run at `b7a372a`. No record of a run on a physical Windows machine | CI logs |
| Installer is unsigned | README: "not code-signed", `npm run dist:win` "(NSIS, unsigned)" | `README.md` |
| Native Save As dialog | Not exercised by automation; dialog code unit-tested with a fake dialog; the desktop e2e uses the helper's automatic path | `docs/testing.md` |
| Packaged desktop app against a real server | No automated end-to-end test of the packaged app; the desktop e2e starts the Electron app with a config file | `docs/traceability.md`, `docs/testing.md` |
| TLS (nginx) | Checked once by hand in a smoke test, no automated test | `docs/traceability.md` |
| Production compose, `db-dump.sh`, `db-restore.sh` | Checked by a manual smoke test; no CI test | `docs/traceability.md` |
| Browser and desktop e2e | Ran against a snapshot copy of an unmerged backend working tree (one unfinished integration test left out). The docs say to re-run without `BACKEND_DIR` after the merge; no record of that re-run in the repository | `docs/testing.md` |
| Load, accessibility audits, browsers other than Chromium | Not covered | `docs/testing.md` |
| Visual check of the PDF | Not covered | `docs/traceability.md` FR-18 |
| Client, desktop and e2e totals in section 1 | Recorded figures, not re-run in this pack | `docs/testing.md` |
| Real requirement text from the course | Not in the repository; FR/NFR wording is the short form in traceability.md | this pack |
| Dates of work before 2026-11-07 | Not in the repository (all 84 commits at `b7a372a` are dated 2026-11-07) | `git log` |

## 5. Other checked facts useful for the analysis

- 84 commits on `HEAD` (`b7a372a`); the first is stamped 2026-11-07 15:29 UTC and the last 20:38 UTC. The release branch adds three commits stamped 2026-11-08 16:37:58 UTC and a merge at 16:38:13.
- Merged PR sizes (GitHub): #1 +14095/-10, #2 +4795/-34, #3 +7781/-593, #4 +7960/-102, #5 +2614/-294, #6 +1215/-226, #7 +2363/-24, #8 +1751/-31, #9 +1679/-71, #10 +68/-29 (16 files); additions/deletions include screenshots and lock files.
- Code size at `b7a372a`: server main 8852 lines in 184 files, server tests 7645 lines; client source 10224 lines excluding tests plus 4685 lines of client tests; desktop 1164 lines.
- Conventions in `AGENTS.md` (small classes, constructor injection, DTO records, service-layer authorization, explicit state machine, Flyway-only schema changes); only NFR-03 is flagged as unchecked by a test.
