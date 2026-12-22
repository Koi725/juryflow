# Tests

> **Note (version 1.2.0):** these facts were recorded for version 1.1.0, when the client was a Next.js app inside Electron. In 1.2.0 the client is a JavaFX desktop app (`client-fx/`) and the old client and Electron shell were removed. See [javafx-changes.md](javafx-changes.md) for what changed and the README for current test results.


## 1. Suite inventory

Figures in the "Last recorded result" column are copied from `docs/testing.md` ("results of the last full run (2026-11-07, macOS, Docker Desktop)"). Only the two server suites were re-run for this pack (on 2026-11-08, see sections 3 and 4); the client, desktop and e2e figures are the recorded ones. The "static count" column was counted with `grep` on the sources.

| Suite | Command | Covers | Last recorded result (2026-11-07, docs/testing.md) | Static count (this pack, source files) |
|---|---|---|---|---|
| Server unit tests | `./scripts/test.sh` (surefire) | Domain rules (state machine, grade formula, group rules, deadlines, criteria lock), validation, token handling, login rate limiter, services with mocked repositories, Excel importer, password-change gate, demo seeder. JUnit 5 + Mockito, no Spring context | 347 passed, 0 failed | 37 `*Test` classes with tests (plus 3 shared base classes whose names end in `Test`); 218 annotated methods. **Re-run 2026-11-08 at `b7a372a`: 381 passed, 0 failed.** After the hardening batch (same day): **397 passed, 0 failed**, 40 classes |
| Server integration tests | `./scripts/test.sh` (failsafe, Testcontainers PostgreSQL) | Every controller over HTTP with real security (401/403/404/409 and error codes), Flyway migrations, whole lifecycle (`WorkflowLifecycleIT`), uploads, jury grading, minutes PDF | 148 passed, 0 failed, `BUILD SUCCESS` in 1:10 min | 27 `*IT` classes; 178 annotated methods. **Re-run 2026-11-08 at `b7a372a`: 178 passed, 0 failed**, `BUILD SUCCESS` in 1:26 min. After the hardening batch: **187 passed, 0 failed**, 30 classes, `BUILD SUCCESS` in 1:46 min |
| Client typecheck | `cd client && npm run typecheck` | TypeScript types | no errors | - |
| Client tests | `cd client && npm test` (Vitest 5 + React Testing Library) | Mock services, every HTTP service against JSON in the API shape, HTTP client (error codes, 401, 403 `PASSWORD_CHANGE_REQUIRED`, 429, downloads), every screen render and main interactions | 416 passed in 51 files | 51 `*.test.ts(x)` files |
| Client build | `cd client && npm run build` | Static export | 23 pages | 21 `page.tsx` files under `client/src/app` (the recorded build says 23 pages) |
| Desktop shell tests | `cd desktop && npm test` (Node test runner) | Runtime config, CSP builder, `app://juryflow` protocol (path handling, traversal), navigation policy, save-file helper | 25 passed | 5 `*.test.cjs` files |
| Installed-app window check (macOS stand-in) | `node desktop/scripts/installed-smoke.mjs --launch <electron> --launch-arg .` | Origin `app://juryflow`, heading, login form, preload bridge, screenshot | passed (development-mode Electron, not the installer) | - |
| Workflow files | `actionlint .github/workflows/*.yml` | Workflow syntax and shell steps | no findings | 2 workflow files |
| Browser e2e | `./scripts/client-e2e.sh` | Full lifecycle in the browser against a real backend in Docker (steps 1 to 11 listed in docs/testing.md) | passed, 38 screenshots | `client/scripts/e2e.mjs` |
| Desktop e2e | `./scripts/client-e2e.sh desktop` | Real Electron app in `api` mode: login renders, 401 without token (CORS), sign-in, Students screen, `minutes.pdf` saved through the bridge, no CSP/CORS errors | passed | `client/scripts/e2e.mjs` (desktop part) |
| Admin smoke (empty server) | `./scripts/client-api-smoke.sh` | Course, edition, milestones, criteria (100.5 refused, 100 saved), student registration, Excel import dry run and commit | passed, 14 screenshots | `client/scripts/api-smoke.mjs` |
| Final screenshots | `./scripts/client-e2e.sh capture` | 21 screens, 1440 x 900 | 21 screenshots | `client/scripts/capture-final.mjs` |
| Windows installer smoke | `.github/workflows/desktop-windows.yml` on `windows-latest` | Silent install, launch, attach over CDP, check window, uninstall | **not run successfully** (see quality-facts.md: the job failed before this step on GitHub) | `desktop/scripts/installed-smoke.mjs` |

Count check: the recorded 347 + 148 = 495 does not describe the current tree. At `b7a372a` the server ran 381 + 178 = 559 tests (section 3 gives the breakdown and the reason); after the hardening batch it runs 397 + 187 = 584 (section 4). Use the figures of sections 3 and 4 for the report.

### Server test classes per module (static, after the hardening batch)

| Module (package) | `*Test` classes | `*IT` classes | Test source lines |
|---|---|---|---|
| architecture | 1 | 0 | 181 |
| audit | 2 | 3 | 433 |
| auth | 7 | 2 | 848 |
| common | 1 | 0 | 86 |
| criterion | 2 | 2 | 531 |
| defence | 1 | 1 | 201 |
| deliverable | 1 | 1 | 239 |
| demo | 1 | 1 | 106 |
| edition | 6 | 5 | 1246 |
| grading | 2 | 1 | 325 |
| health | 1 | 1 | 91 |
| importer | 4 | 1 | 677 |
| milestone | 2 | 1 | 292 |
| minutes | 1 | 1 | 346 |
| project | 4 | 4 | 1309 |
| security | 0 | 4 | 444 |
| user | 4 | 2 | 663 |
| **Total** | **40** | **30** | 8018 |

Shared bases in `server/src/test/java/pt/ua/juryflow/`: `PostgresIntegrationTest`, `ApiIntegrationTest`, `WorkflowIntegrationTest` (no test methods; the last two match the `*Test` file name pattern but are not test classes; their 411 lines are not in the table). Per-class annotated and executed counts: [data/server-test-counts.csv](data/server-test-counts.csv).

## 2. Representative test cases per FR

Method names are copied from the test sources. "Result" for the server tests is the suite-level result of the re-run on 2026-11-08 (381 unit and 178 integration tests, 0 failures, 0 errors, 0 skipped); the per-class report files confirm each named class ran, individual method results were not listed one by one.
"How": **IT** = HTTP call against the full Spring context with PostgreSQL in Testcontainers; **unit** = JUnit/Mockito without Spring; **client** = Vitest.

| FR | Test class | Test method / scope | What it verifies | How | Result |
|---|---|---|---|---|---|
| FR-01 | `AuthFlowIT` | `loginMeLogoutFlow` | Login returns a token, `/api/me` works, logout revokes it | IT | passed (full verify 2026-11-08) |
| FR-01 | `AuthFlowIT` | `onlyTheTokenHashIsPersisted` | The raw token is not stored | IT | passed (full verify 2026-11-08) |
| FR-01 | `SecurityHardeningIT` | `tooManyFailedLoginsForOneUsernameAnswer429EvenWithTheRightPassword` | Rate limit gives 429 even with the right password | IT | passed (full verify 2026-11-08) |
| FR-01 | `SecurityHardeningIT` | `anAdminRegisteredStudentMustChangeThePasswordBeforeDoingAnythingElse` | Forced password change gate | IT | passed (full verify 2026-11-08) |
| FR-02 | `AdminProfessorIT` | `anAdminCannotRemoveTheirOwnRights` | Admin cannot remove own admin flag | IT | passed (full verify 2026-11-08) |
| FR-02 | `SchemaConstraintsIT` | `databaseRejectsAdminStudent` | Database refuses the admin flag on a student | IT | passed (full verify 2026-11-08) |
| FR-02 | `WorkflowLifecycleIT` | `everyStepIsRestrictedByRoleAndRelationship` | Each workflow step checks role and relationship | IT | passed (full verify 2026-11-08) |
| FR-03 | `EditionLifecycleIT` | `anEditionWithProjectsOrSubmittedFilesCannotBeDeleted` | `EDITION_NOT_EMPTY` rule | IT | passed (full verify 2026-11-08) |
| FR-03 | `CourseEditionIT` | `editionsAreUniquePerCourseAndAcademicYear` | Unique course + year gives 409 | IT | passed (full verify 2026-11-08) |
| FR-04 | `UserAdminIT` | `duplicateUsernameOrStudentNumberIsAConflict` | 409 on duplicates | IT | passed (full verify 2026-11-08) |
| FR-04 | `EnrolmentIT` | `enrolmentIsIdempotent` | Repeated enrolment reports `alreadyEnrolled` | IT | passed (full verify 2026-11-08) |
| FR-05 | `StudentImportIT` | `anyRowErrorMeansNothingIsWritten` | All-or-nothing import | IT | passed (full verify 2026-11-08) |
| FR-05 | `StudentImportIT` | `theImportStaysLimitedTo2MbEvenThoughDeliverablesMayBeLarger` | 2 MB import limit | IT | passed (full verify 2026-11-08) |
| FR-06 | `MilestoneIT` | `duplicateNameInTheSameEditionIsAConflictButNotAcrossEditions` | Name unique per edition | IT | passed (full verify 2026-11-08) |
| FR-07 | `CriterionIT` | `weightsCannotExceed100WhenCreatingOrUpdating` | Weight total rule | IT | passed (full verify 2026-11-08) |
| FR-07 | `CriterionLockIT` | `theDatabaseRefusesDirectChangesToLockedCriteria` | Trigger blocks edits after a sheet is submitted | IT | passed (full verify 2026-11-08) |
| FR-08 | `WorkflowLifecycleIT` | `groupRulesAreEnforced` | Group of 2 to 5, enrolled, free students | IT | passed (full verify 2026-11-08) |
| FR-08 | `ProjectTest` | `groupsHaveTwoToFiveDistinctStudents` | Entity rule for the group | unit | passed (full verify 2026-11-08) |
| FR-09 | `WorkflowLifecycleIT` | `rejectingAProposalFreesItsStudents` | Reject frees students, project stays in history | IT | passed (full verify 2026-11-08) |
| FR-09 | `WorkflowLifecycleIT` | `decisionsAreValidated` | Comment and supervisor required where stated | IT | passed (full verify 2026-11-08) |
| FR-10 | `SupervisorReassignIT` | `notOnceTheDefenceIsScheduled` | `SUPERVISOR_CHANGE_NOT_ALLOWED` after scheduling | IT | passed (full verify 2026-11-08) |
| FR-10 | `SupervisorReassignIT` | `theChangeIsInTheHistoryWithTheOldAndTheNewSupervisor` | History event written | IT | passed (full verify 2026-11-08) |
| FR-11 | `DeliverableAccessIT` | `filesAreCheckedByTypeSignatureAndSize` | `.pdf`/`.zip`, signature, size checks | IT | passed (full verify 2026-11-08) |
| FR-11 | `DeliverableAccessIT` | `replacingAddsAVersionAndKeepsTheCommentsUntilTheSupervisorAcknowledges` | Versioning | IT | passed (full verify 2026-11-08) |
| FR-12 | `DeliverableAccessIT` | `onlyTheSupervisorOfThisProjectReviews` | Review rights | IT | passed (full verify 2026-11-08) |
| FR-13 | `WorkflowLifecycleIT` | `finalSubmissionIsBlockedAfterTheDeadlineButIntermediateOnesAreOnlyFlaggedLate` | `FINAL_DEADLINE_PASSED` vs `late` flag | IT | passed (full verify 2026-11-08) |
| FR-14 | `DefenceSchedulingConcurrencyIT` | `twoRequestsForTheSameSlotAndJuryLeaveExactlyOneDefence` | Parallel requests: one 200, one 409, one row | IT | passed (full verify 2026-11-08) |
| FR-14 | `WorkflowLifecycleIT` | `theJuryHasExactlyThreeDistinctProfessors` | Jury of 3 distinct professors | IT | passed (full verify 2026-11-08) |
| FR-14 | `DefenceTest` | `slotsOverlapWhenTheyShareAnyMoment` | Overlap rule | unit | passed (full verify 2026-11-08) |
| FR-10, FR-14 | `SupervisorSchedulingRaceIT` | `aReassignmentRacingASchedulingRequestLeavesAConsistentProject`, `aReassignmentWaitsForTheProjectLock`, `aSchedulingRequestWaitsForTheProjectLock` | A reassignment racing a scheduling request (8 rounds) ends consistent: reassignment before the scheduling in the history, or refused with 409; both paths wait for the project row lock | IT (threads, MockMvc, PostgreSQL) | passed (full verify 2026-11-08) |
| FR-15 | `WorkflowLifecycleIT` | `theSessionNeedsAStudentAndAJuryMemberPresentToClose` | Closing rule | IT | passed (full verify 2026-11-08) |
| FR-16 | `WorkflowLifecycleIT` | `scoresAreValidatedAndASubmittedSheetIsLocked` | Score validation, locked sheet | IT | passed (full verify 2026-11-08) |
| FR-16 | `GradeCalculatorTest` | `scoresAreNormalisedToEachCriterionsOwnScale` | Normalisation | unit | passed (full verify 2026-11-08) |
| FR-17 | `GradeCalculatorTest` | `resultsAreRoundedHalfUpToTwoDecimals` | Rounding | unit | passed (full verify 2026-11-08) |
| FR-17 | `HistoryImmutabilityIT` | `finalGradesAndTheirMemberGradesAreImmutable` | Snapshot cannot change | IT | passed (full verify 2026-11-08) |
| FR-17 | `MyGradeIT` | `eachStudentSeesOnlyTheirOwnGradeAfterTheProjectIsClosed` | Own grade only | IT | passed (full verify 2026-11-08) |
| FR-18 | `MinutesPdfIT` | `theMinutesPdfIsValidAndContainsStudentsGradesJuryAndSignatures` | PDF content by text extraction (not layout) | IT (PDFBox) | passed (full verify 2026-11-08) |
| FR-18 | `MinutesPdfIT` | `aDraftIsMarkedUntilEveryJuryMemberSubmitted` | DRAFT mark | IT | passed (full verify 2026-11-08) |
| FR-18 | `MinutesPdfIT` | `theGeneratedPdfIsA4WithTheTitleOnTopAndTheSignaturesAtTheBottomOfTheLastPage` | A4 size, title at the top, section order, signature lines in the bottom quarter of the last page, text inside the margins (PDFBox text positions) | IT (PDFBox) | passed (full verify 2026-11-08) |
| FR-18 | `PdfMinutesRendererLayoutTest` | `aMinimalDocumentIsOneA4PageWithTheSignaturesAtTheBottomOfThatPage`, `aTypicalDocumentPutsTheSignaturesOnAPageOfTheirOwnWhenTheyDoNotFit`, `aLongDocumentKeepsTheSignaturesOnTheLastPage`, `aDraftDocumentHasTheSameLayoutWithTheDraftNoteUnderTheTitle` | Page count and layout for a minimal, a typical, a long and a draft document | unit (PDFBox) | passed (full verify 2026-11-08) |
| FR-19 | `MinutesPdfIT` | `closingNeedsTheProjectToBeGradedAndTheRightPeople` | Close rule | IT | passed (full verify 2026-11-08) |
| FR-20 | `ProjectWorkflowTest` | `everyOtherTransitionIsRefusedWithAConflictAndACode` | All 132 non-allowed pairs refused (12 allowed + 132 refused = 144 pairs; executes as 132 invocations) | unit | passed (full verify 2026-11-08) |
| FR-20 | `WorkflowLifecycleIT` | `illegalTransitionsAnswerConflictWithACode` | 409 `ILLEGAL_TRANSITION` over HTTP | IT | passed (full verify 2026-11-08) |
| FR-21 | `HistoryImmutabilityIT` | `projectEventsAreAppendOnly` | Trigger refuses update/delete | IT | passed (full verify 2026-11-08) |
| FR-21 | `WorkflowLifecycleIT` | `fullLifecycleFromProposalToClosed` | History of each step with actor and states | IT | passed (full verify 2026-11-08) |
| FR-22 | `EditionComparisonIT` | `gradesOnTheBucketBoundariesLandInTheRightBucket` | Grade buckets | IT | passed (full verify 2026-11-08) |
| FR-22 | `EditionComparisonIT` | `anotherCoursesEditionsAreNotMixedIn` | Course isolation | IT | passed (full verify 2026-11-08) |
| NFR-04 | `SchemaConstraintsIT` | `criterionWeightAndScaleAreChecked`, `studentNumberMustBeUnique` | Database constraints | IT | passed (full verify 2026-11-08) |
| NFR-05 | `PasswordStorageIT` | `passwordsAreStoredAsBcryptHashesAndNeverReturned` | BCrypt storage | IT | passed (full verify 2026-11-08) |
| NFR-05 | `CorsConfigIT` | `onlyTheConfiguredOriginsAreAllowed` | CORS origins | IT | passed (full verify 2026-11-08) |
| NFR-05 | `TrustedProxyIT` | `aClientCannotEscapeTheLimitByPrependingForwardedAddresses` | Proxy header handling | IT | passed (full verify 2026-11-08) |
| NFR-06 | `LoginAuditIT` | `auditRowsCannotBeChangedOrDeleted` | Append-only login audit | IT | passed (full verify 2026-11-08) |
| NFR-03 | `ArchitectureTest` | 7 ArchUnit tests: `controllersNeverCallRepositories`, `servicesDoNotDependOnControllers`, `controllersDoNotExposeEntities`, `entitiesDoNotDependOnTheWebLayer`, `entitiesDoNotDependOnDtos`, `nothingDependsOnTheLeafFeatures`, `featurePackageCyclesStayInsideTheDocumentedGroups` | Layering rules on the compiled classes; feature-package cycles pinned to two documented groups | unit (ArchUnit) | passed (full verify 2026-11-08) |
| NFR-06 | `AuditRetentionIT` | `rowsOlderThanTheRetentionPeriodAreDeletedAndNewerRowsStay`, `thePurgeDoesNotOpenTheTableToOtherDeletesOrToUpdates`, `anUpdateIsRefusedEvenInsideATransactionThatSwitchedThePurgeOn`, `theDefaultRetentionIsOneYear` | Purge deletes rows older than 365 days and nothing else; the trigger still refuses other deletes and all updates | IT | passed (full verify 2026-11-08) |
| NFR-06 | `AuditRetentionConfiguredIT`, `AuditRetentionJobTest` | `aShorterRetentionDeletesWhatTheDefaultWouldKeep`; 5 unit tests (cutoff, order of calls, default 365, configured value, values below 1 refused) | `AUDIT_RETENTION_DAYS` is honoured | IT / unit | passed (full verify 2026-11-08) |
| NFR-07 | `DemoProfileIT` | `seedingTwiceChangesNothing` | Demo seeding idempotent | IT | passed (full verify 2026-11-08) |
| NFR-07 | `HealthIT` | `healthIsPublicAndReportsOnlyStatusAndDatabase` | Health endpoint | IT | passed (full verify 2026-11-08) |
| FR-01 to FR-19 (client) | `client/src/components/*/*.test.tsx`, `client/src/services/*/http-*-service.test.ts` | one test file per screen and per HTTP service (51 files) | Render, interactions, request/response shapes | client | passed (suite, 416 tests) |
| NFR-01 | `desktop/test/*.test.cjs` | `app-protocol`, `csp`, `navigation`, `runtime-config`, `save-file` | Desktop shell rules | Node test runner | passed locally (25); **failed on GitHub Actions** (see quality-facts.md) |

## 3. Executed versus annotated server tests

Re-run: `mvn -B verify` in the `maven:3.9-eclipse-temurin-21` image (as `scripts/test.sh` does when there is no local JDK), on a copy of `server/` taken from commit `b7a372a`, Docker Desktop with Testcontainers PostgreSQL 17, on 2026-11-08 (UTC). Result: `Tests run: 381, Failures: 0, Errors: 0, Skipped: 0` (surefire, 37 report files) and `Tests run: 178, Failures: 0, Errors: 0, Skipped: 0` (failsafe, 27 report files), `BUILD SUCCESS`, total time 01:26 min. The repository itself was not touched (the copy was built outside it).

### 3.1 Annotations to executions

| Step | Unit (`*Test`) | Integration (`*IT`) | Total |
|---|---|---|---|
| Methods annotated `@Test` or `@ParameterizedTest` (regex `^\s*@(Test|ParameterizedTest)\b` over `server/src/test`) | 218 | 178 | 396 |
| Of which `@ParameterizedTest` methods | 5 | 0 | 5 |
| Invocations of those 5 methods | 168 | 0 | 168 |
| Extra executions (invocations minus the 5 annotated methods) | +163 | 0 | +163 |
| **Executed (surefire / failsafe reports)** | **381** | **178** | **559** |

The earlier figure of 398 annotations (pack version 1) was a miscount: its pattern also matched other annotations that start with `@Test` and counted 180 in the integration classes. The correct annotated total is 396. `@MethodSource`, `@EnumSource`, `@CsvSource`, `@ValueSource`, `@RepeatedTest`, `@TestFactory`, `@Nested` and `@Disabled`: only `@MethodSource` (2 uses) and `@EnumSource` (3 uses) occur; the others are not used in `server/src/test`.

### 3.2 The five parameterized methods

| Class | Method | Source of the cases | Invocations |
|---|---|---|---|
| `ProjectWorkflowTest` | `everyAllowedTransitionPasses` | `@MethodSource("allowed")`: the 12 allowed transitions | 12 |
| `ProjectWorkflowTest` | `everyOtherTransitionIsRefusedWithAConflictAndACode` | `@MethodSource("illegal")`: every other pair, 12 x 12 - 12 | 132 |
| `ProjectWorkflowTest` | `nextStatesMatchTheTable` | `@EnumSource(WorkflowState.class)`: the 12 states | 12 |
| `SupervisorServiceTest` | `theSupervisorCanBeReplacedBeforeTheDefenceIsScheduled` | `@EnumSource` with names `SUPERVISOR_ASSIGNED`, `IN_PROGRESS`, `FINAL_SUBMITTED` | 3 |
| `SupervisorServiceTest` | `everyOtherStateAnswersConflict` | `@EnumSource` with 9 listed states | 9 |
| | | **Total** | **168** |

`ProjectWorkflowTest`: 8 annotated methods, 161 executed (5 plain tests + 12 + 132 + 12). `SupervisorServiceTest`: 6 annotated, 16 executed (4 plain + 3 + 9). All other classes execute exactly as many tests as they have annotated methods.

### 3.3 Why docs/testing.md says 347 and 148

`docs/testing.md` records 347 unit and 148 integration tests. Checked against git: the commit that holds that document (`3cb5078`, tip of `feature/client-polish`) does not contain the backend-polish merge (`2ffd297` is not an ancestor of `3cb5078`; `git merge-base --is-ancestor`). Counting that tree the same way gives:

| Tree | Unit annotated | Unit from parameterization | Unit executed | IT annotated = executed |
|---|---|---|---|---|
| `3cb5078` (static count) | 194 | +153 (`ProjectWorkflowTest` only; `SupervisorServiceTest` does not exist there) | 347 | 148 |
| `b7a372a` (re-run) | 218 | +163 | 381 | 178 |

So the documented figures are exact for the tree without PR #8 (`feature/backend-polish`), and the current tree adds 34 unit and 30 integration tests. The files in `server/src/test` that exist at `b7a372a` and not at `3cb5078` are 8 test classes: `DefenceSchedulingConcurrencyIT`, `EditionLifecycleIT`, `LoginAuditIT`, `LoginAuditServiceTest`, `MyGradeIT`, `MyGradeServiceTest`, `SupervisorReassignIT`, `SupervisorServiceTest`; 3 existing test files were also changed (11 files in `git diff 3cb5078 HEAD --stat -- server/src/test`). The 347 figure at `3cb5078` is a static count (not an execution); the 148 and 347 agree with the recorded run. `docs/testing.md` was not edited (outside this task); its server figures are stale for the merged tree. The older build folder `server/target` in this worktree (381 unit, 178 integration, 2026-11-07 19:15) agrees with the 2026-11-08 re-run.

## 4. After the hardening batch (2026-11-08)

Run: `mvn -B clean verify` in the `maven:3.9-eclipse-temurin-21` container on the worktree's `server/` (branch `feature/backend-hardening`, base `d8e2046`), Testcontainers PostgreSQL 17, JaCoCo agent attached. Result: surefire `Tests run: 397, Failures: 0, Errors: 0, Skipped: 0` (40 classes); failsafe `Tests run: 187, Failures: 0, Errors: 0, Skipped: 0` (30 classes); `BUILD SUCCESS`, total time 01:46 min. Total 584. Per class: [data/server-test-counts.csv](data/server-test-counts.csv).

| | Unit | Integration | Total |
|---|---|---|---|
| At `b7a372a` (section 3) | 381 | 178 | 559 |
| `ArchitectureTest` (7 `@ArchTest` rules; `@ArchTest` is not `@Test`, so it is not in the annotation count) | +7 | | +7 |
| `AuditRetentionJobTest` | +5 | | +5 |
| `PdfMinutesRendererLayoutTest` | +4 | | +4 |
| `SupervisorSchedulingRaceIT` | | +3 | +3 |
| `AuditRetentionIT` | | +4 | +4 |
| `AuditRetentionConfiguredIT` | | +1 | +1 |
| `MinutesPdfIT.theGeneratedPdfIsA4With...` | | +1 | +1 |
| **After the batch** | **397** | **187** | **584** |

Annotated `@Test`/`@ParameterizedTest` methods: 227 unit (218 + 5 + 4) and 187 integration; the 163 extra executions of the five parameterized methods (section 3.2) and the 7 `@ArchTest` rules make 227 + 163 + 7 = 397.

Two mutation checks were made by hand during the work (code changed, test run, code restored): adding a repository field to a controller made `controllersNeverCallRepositories` fail; removing the project row lock from `ProjectAccess.loadForUpdate` made `SupervisorSchedulingRaceIT.aReassignmentRacingASchedulingRequestLeavesAConsistentProject` fail (the inconsistent order occurred). Without the lock the two "waits" tests still passed; the reason was not investigated (the update of the project row in each request contends for the same row lock, which is likely but was not checked), so the race test is the one that proves the lock.
