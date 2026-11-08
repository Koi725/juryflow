# Quality facts (material for the critical-analysis chapter)

Facts only. Each item names where it comes from. Version 2 of this file (2026-11-08): the server test figures come from a re-run, the CI section covers the fix and the first Windows smoke run, and the limitation list follows the corrected `docs/traceability.md`.

## 1. Test totals

| Suite | Result | Where it comes from |
|---|---|---|
| Server unit tests | **381 passed**, 0 failed, 0 errors, 0 skipped (37 classes) | Re-run 2026-11-08, `mvn -B verify` in `maven:3.9-eclipse-temurin-21` on a copy of `server/` at `b7a372a` |
| Server integration tests | **178 passed**, 0 failed, 0 errors, 0 skipped (27 classes, Testcontainers PostgreSQL 17) | same run, `BUILD SUCCESS` in 01:26 min |
| Server total | 559 | same run |
| Client tests | 416 passed in 51 files; typecheck no errors; build 23 pages | `docs/testing.md` (2026-11-07), not re-run |
| Desktop shell tests | 25 passed | `docs/testing.md` (2026-11-07); also 25 passed with the glob form in a `node:22` container on 2026-11-08, see section 2 |
| Browser e2e / desktop e2e / admin smoke | passed (38 + 3 / 14 screenshots) | `docs/testing.md`, not re-run |

`docs/testing.md` records 347 unit and 148 integration server tests. Those figures are exact for the tree at `3cb5078` (it does not contain the backend-polish merge) and stale for `b7a372a`. The breakdown (396 annotated methods, 5 parameterized methods that execute 168 times, 559 executed) is in [tests.md](tests.md) section 3 and [data/server-test-counts.csv](data/server-test-counts.csv).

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
| In this worktree (`feature/report-assets`, based on `b7a372a`) | the fix is **not** present |

### 2.4 Runs after the fix (observed 2026-11-08, 16:42 to 16:44 UTC)

| Run | Ref | Result seen |
|---|---|---|
| CI, push and pull request | `feature/release-1.1` (`0e7ab24`) | completed, success (2 runs) |
| CI, push | `dev`, `staging`, tag `v1.1.0` (`675fd1b`) | completed, success (3 runs); for `staging` and `v1.1.0` all four jobs (server image, `mvn verify`, client, desktop unit tests) are success |
| Desktop (Windows installer and smoke test), run 42500907232 | tag `v1.1.0` (`675fd1b`), `windows-latest` | completed, **success** at 16:42:54 UTC. Steps 1 to 8 success. The `Build the Windows installer` step ran `npm test` (log shows the desktop tests `ok`) and electron-builder; the smoke step log shows: installer `JuryFlow-Setup-1.1.0-x64.exe` run with `/S` into a temp folder, then `{"url":"app://juryflow/","origin":"app://juryflow","heading":"JuryFlow","username":true,"password":true,"bridge":true}`, a screenshot written, the uninstaller run with `/S`, `uninstalled`, `installed-smoke passed` |

This is the first run of the installed-app smoke test on GitHub. It ran on a GitHub-hosted Windows runner. The log also contains one line `GPU process exited unexpectedly: exit_code=1` before the uninstall; the step still ended with `installed-smoke passed`. The repository holds no record of the installer being run on a physical Windows machine.

## 3. Known limitations and open gaps (corrected `docs/traceability.md`)

1. The minutes PDF layout is not checked visually, only by text content (FR-18).
2. No architecture test for the layering (NFR-03); the layering is a convention in `AGENTS.md`.
3. No automated test of TLS, compose files, backup and restore, and no automated dependency or vulnerability scan (NFR-05, NFR-07); verified by hand. CI builds the server image (`docker build`, no push) only.
4. Only login attempts and project history are audited; reads and other administrative changes (user and edition edits) are not; the login audit has no retention job (NFR-06; the only `@Scheduled` job is the token cleanup).
5. A supervisor reassignment is not locked against a concurrent scheduling request (FR-10; `SupervisorService` holds no lock).
6. Windows: at `b7a372a` CI cannot build the installer (section 2); the fix and the first successful smoke run are on `v1.1.0`. The installer is not code-signed (README). No automated end-to-end test of the packaged app against a real server (NFR-01).
7. Login rate limit state is in memory: lost on restart and not shared between server instances (`docs/domain.md`).
8. The partial unique index "one active project per student and edition" is tested through the API, not by a direct insert (NFR-04).
9. The double-booking concurrency test is one pair of requests per test, not a stress test (FR-14).
10. Deadline checks use the server clock only (FR-13).
11. History does not record session saves or score drafts (FR-21).
12. Mock and HTTP client services are tested separately; no single suite runs against both (`docs/testing.md`).

Closed since the first version of the traceability table: admin screens for professors and the login audit, edition update and delete, the criteria-lock UI, supervisor reassignment, the student's own grade, the edition comparison screen, and the client wiring of every service to the API (checked in `client/src`, 2026-11-08).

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
