# Requirements (FR-01 to FR-22, NFR-01 to NFR-07)

Source of the IDs, wording and test lists: `docs/traceability.md`, re-checked on 2026-11-08 against the code at commit `b7a372a` (the statuses below are the corrected ones). Requirement text is the short form used there; the original course wording is not in the repository.
Status values: **implemented** (traceability "OK"), **partial** (traceability "PARTIAL"), **not covered** (traceability "GAP"). The status column is the one recorded in the corrected `docs/traceability.md`.
CSV copy: [data/requirements.csv](data/requirements.csv).

## Functional requirements

| ID | Requirement | Type | Status | Evidence: endpoints | Evidence: screens (client route) | Evidence: main tests |
|---|---|---|---|---|---|---|
| FR-01 | Login with username/password | functional | implemented | `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/me`, `POST /api/me/password` | `/login`, `/account` | `AuthFlowIT`, `AuthServiceTest`, `SecurityHardeningIT`, `LoginRateLimiterTest`, `PasswordChangeGateFilterTest`; client `login.test.tsx`, `account.test.tsx` |
| FR-02 | Roles Student/Professor (admin flag) | functional | implemented | `POST /api/users/professors`, `PUT /api/users/{id}/admin`, `GET /api/professors`, `GET /api/admin/audit/logins`, role checks on all endpoints | `/admin/professors`, `/admin/login-activity` | `AccessGuardTest`, `AdminProfessorIT`, `SchemaConstraintsIT.databaseRejectsAdminStudent`, `WorkflowLifecycleIT.everyStepIsRestrictedByRoleAndRelationship`, `LoginAuditIT`; client `professors-admin.test.tsx`, `login-activity.test.tsx` |
| FR-03 | Manage course editions | functional | implemented | `POST/GET/PUT /api/courses`, `POST/GET /api/courses/{id}/editions`, `GET/PUT/DELETE /api/editions/{id}`, `GET /api/editions/mine` | `/admin/editions` | `CourseEditionIT`, `EditionLifecycleIT`, `EditionServiceTest`, `SchemaConstraintsIT`; client `edition-admin.test.tsx` (edit year, delete, `EDITION_NOT_EMPTY`), `http-edition-service.test.ts` |
| FR-04 | Register students manually | functional | implemented | `POST /api/users/students`, `GET /api/users`, `POST /api/users/{id}/deactivate`, `.../reactivate`, `POST/GET/DELETE /api/editions/{id}/students` | `/admin/students` | `UserAdminIT`, `EnrolmentIT`, `PasswordStorageIT`; client `students-admin.test.tsx` |
| FR-05 | Import students from Excel | functional | implemented | `POST /api/editions/{id}/students/import?dryRun=` | `/admin/students` (import) | `StudentImportIT`, `StudentSheetReaderTest`, `ImportRowValidatorTest`, `PasswordGeneratorTest` |
| FR-06 | Milestones and deadlines per edition | functional | implemented | `GET/POST/PUT/DELETE /api/editions/{id}/milestones...` | `/admin/editions` | `MilestoneIT`, `MilestoneServiceTest`, `MilestoneTest` |
| FR-07 | Assessment criteria, weights, scale per edition | functional | implemented | `GET/POST/PUT/DELETE /api/editions/{id}/criteria...` | `/admin/editions` | `CriterionIT`, `CriterionLockIT`, `CriterionServiceTest`, `SchemaConstraintsIT.criterionWeightAndScaleAreChecked`; client `edition-admin.test.tsx` (locked editor, `CRITERIA_LOCKED`) |
| FR-08 | Submit proposal (members, theme, summary) | functional | implemented | `POST /api/projects`, `PUT /api/projects/{id}`, `GET /api/projects/mine`, `GET /api/projects/candidates`, `GET /api/projects/{id}` | `/student/proposal`, `/student` | `WorkflowLifecycleIT.groupRulesAreEnforced`, `...changesRequestedCanBeEditedAndResubmitted`, `ProjectTest` |
| FR-09 | Approve / reject / request changes | functional | implemented | `POST /api/projects/{id}/evaluation`, `POST /api/projects/{id}/decision`, `GET /api/projects?states=` | `/professor/proposal-review`, `/professor` | `WorkflowLifecycleIT.decisionsAreValidated`, `...rejectingAProposalFreesItsStudents`, `ProjectWorkflowTest`, `ProjectPolicyTest` |
| FR-10 | Assign supervisor | functional | implemented | `POST /api/projects/{id}/decision` (approve + `supervisorId`), `PUT /api/projects/{id}/supervisor`, `GET /api/professors` | `/professor/proposal-review`; reassignment on `/professor/project` | `SupervisorReassignIT`, `SupervisorServiceTest`, `WorkflowLifecycleIT.fullLifecycleFromProposalToClosed`; client `project-detail.test.tsx` (reassignment) |
| FR-11 | Submit intermediate deliverables | functional | implemented | `POST/GET /api/projects/{id}/deliverables`, `GET /api/deliverables/{id}/download` | `/student/project/deliverable`, `/student/project` | `DeliverableAccessIT`, `DeliverableFileNameTest`, `WorkflowLifecycleIT.submissionsAreRefusedUntilTheProjectHasASupervisor` |
| FR-12 | Supervisor acknowledges and comments | functional | implemented | `GET /api/deliverables/awaiting-review`, `GET /api/deliverables/{id}/review`, `POST .../acknowledge`, `POST .../comments` | `/professor/deliverable-review` | `DeliverableAccessIT.onlyTheSupervisorOfThisProjectReviews`, `...theSupervisorSeesWhatIsWaitingForReview` |
| FR-13 | Final submission with server-enforced deadline | functional | implemented | `POST /api/projects/{id}/deliverables` (FINAL milestone), 409 `FINAL_DEADLINE_PASSED` | `/student/project/deliverable` | `WorkflowLifecycleIT.finalSubmissionIsBlockedAfterTheDeadlineButIntermediateOnesAreOnlyFlaggedLate`, `MilestoneTest` |
| FR-14 | Form jury (3) and schedule defence | functional | implemented | `PUT/GET /api/projects/{id}/defence`, `GET /api/defences`, `GET /api/defences/jury`, `GET /api/professors` | `/professor/defence-scheduling` | `WorkflowLifecycleIT.theJuryHasExactlyThreeDistinctProfessors`, `...aProfessorCannotBeDoubleBooked`, `DefenceSchedulingConcurrencyIT`, `DefenceTest` |
| FR-15 | Record session: participants, time per party, behaviour | functional | implemented | `GET/PUT /api/projects/{id}/session`, `POST .../session/close` | `/professor/defence-session` | `WorkflowLifecycleIT.theSessionNeedsAStudentAndAJuryMemberPresentToClose`, `...sessionRecordsAreCheckedAgainstTheProject` |
| FR-16 | Jury scores each student per criterion | functional | implemented | `GET /api/projects/{id}/grading`, `PUT .../grading/scores`, `POST .../grading/submit` | `/professor/grading` | `WorkflowLifecycleIT.scoresAreValidatedAndASubmittedSheetIsLocked`, `GradeCalculatorTest`, `CriterionLockIT` |
| FR-17 | Individual final grade per student | functional | implemented | `POST .../grading/submit` (snapshot), `GET /api/projects/{id}/grades`, `GET /api/projects/{id}/my-grade` | `/professor/grading`, `/professor/minutes`, student project page (own grade) | `GradeCalculatorTest`, `MinutesPdfIT`, `HistoryImmutabilityIT`, `MyGradeIT`, `MyGradeServiceTest`; client `project-detail.test.tsx` (own grade) |
| FR-18 | Jury minutes PDF ready to sign | functional | partial | `GET /api/projects/{id}/minutes`, `GET .../minutes.pdf` | `/professor/minutes` | `MinutesPdfIT`; client `minutes-preview.test.tsx`. Gap: PDF checked by text only, not layout |
| FR-19 | Close project | functional | implemented | `POST /api/projects/{id}/close` | `/professor/minutes` | `MinutesPdfIT.closingNeedsTheProjectToBeGradedAndTheRightPeople`, `WorkflowLifecycleIT.fullLifecycleFromProposalToClosed` |
| FR-20 | Server-controlled states and transitions | functional | implemented | all state-changing endpoints; 409 `ILLEGAL_TRANSITION` | all screens | `ProjectWorkflowTest`, `ProjectTest`, `ProjectPolicyTest`, `WorkflowLifecycleIT.illegalTransitionsAnswerConflictWithACode` |
| FR-21 | Traceable action history | functional | implemented | `GET /api/projects/{id}/events` | `/student/project` (history) | `HistoryImmutabilityIT.projectEventsAreAppendOnly`, `WorkflowLifecycleIT.fullLifecycleFromProposalToClosed` |
| FR-22 | Editions separate but comparable | functional | implemented | `GET /api/courses/{id}/editions/comparison` | `/professor/comparison` | `EditionComparisonIT`, `EditionComparisonServiceTest`, `CriterionLockIT`; client `edition-comparison.test.tsx`, `http-edition-service.test.ts` |

## Non-functional requirements

| ID | Requirement | Type | Status | Evidence |
|---|---|---|---|---|
| NFR-01 | Windows desktop client | non-functional (platform) | partial | `desktop/` (Electron, `app://juryflow`, NSIS installer); `.github/workflows/desktop-windows.yml`; tests `desktop/test/*.test.cjs`, `desktop/scripts/smoke.cjs`, `SecurityHardeningIT.thePreflightFromTheDesktopAppIsAllowed`, `CorsConfigIT`. Gap: at this commit the CI Windows job failed at `npm test` (`node --test test/` on Node 22), fix on branch `feature/release-1.1`; installer never run on Windows (see quality-facts.md) |
| NFR-02 | Client-server, OO languages | non-functional (architecture) | implemented | Java 21 server (Spring Boot, REST/JSON), TypeScript client; `docs/diagrams/07-architecture.puml`; `scripts/client-api-smoke.sh` |
| NFR-03 | MVC / layered structure | non-functional (architecture) | not covered | Convention in `AGENTS.md` (controller, service, repository/entity, DTO records); no automated check |
| NFR-04 | PostgreSQL with integrity constraints | non-functional (data) | implemented | Flyway V1-V6 (constraints, partial unique indexes, immutability and lock triggers), `ddl-auto: validate`; `SchemaConstraintsIT`, `HistoryImmutabilityIT`, `CriterionLockIT.theDatabaseRefusesDirectChangesToLockedCriteria` |
| NFR-05 | Security: hashing, server-side authorization, validation, TLS-ready | non-functional (security) | partial | BCrypt, hashed tokens, `AccessGuard`/`ProjectPolicy`, `jakarta.validation`, rate limiting, CORS, nginx TLS example; `PasswordStorageIT`, `AuthFlowIT.onlyTheTokenHashIsPersisted`, `SecurityHardeningIT`, `RequestValidationTest`, `TrustedProxyIT`. Gap: TLS and dependency scan not automated |
| NFR-06 | Auditability | non-functional (audit) | implemented | `project_events`, `auth_events`, `final_grades`, deliverable sha256; `HistoryImmutabilityIT`, `LoginAuditIT`, `SupervisorReassignIT.theChangeIsInTheHistory...` |
| NFR-07 | Deployable from source with database delivery | non-functional (deployment) | partial | `server/Dockerfile`, `docker-compose.yml`, `deploy/docker-compose.prod.yml`, `scripts/db-dump.sh`, `scripts/db-restore.sh`; `DemoProfileIT`, `HealthIT`. Gap: compose and backup scripts checked by hand, not in CI |

NFR-01 to NFR-07 have no `type` split in the source; the "type" column above is a label added in this pack (the category the traceability row describes).

## Status summary (corrected traceability, 2026-11-08)

| Status | Count | IDs |
|---|---|---|
| implemented | 24 | FR-01 to FR-17, FR-19 to FR-22, NFR-02, NFR-04, NFR-06 |
| partial | 4 | FR-18 (PDF layout not checked visually), NFR-01, NFR-05, NFR-07 |
| not covered | 1 | NFR-03 (layering has no automated check) |

Changes against the first version of this pack: FR-02 and FR-22 moved from partial to implemented; they were partial only because the client had no screen, and the screens (`/admin/professors`, `/admin/login-activity`, `/professor/comparison`) exist in the current code. The details of what the traceability table changed are in the "Closed since the previous version" paragraph of `docs/traceability.md`.
