# Functional mapping: UC - FR - screen - endpoint - test

Built from the same data as [use-cases.md](use-cases.md). Endpoints, screens and test lists follow `docs/traceability.md`; re-checked on 2026-11-08 against the current `client/src`, matching the corrected traceability (see [requirements.md](requirements.md)). Test names are class names (or `Class.method`) from `server/src/test` and file names from `client/src`. CSV: [data/functional-mapping.csv](data/functional-mapping.csv)

| UC | Name | FR | Screen (client route) | Endpoints | Tests |
|---|---|---|---|---|---|
| UC-01 | Log in | FR-01, NFR-05 | /login | POST /api/auth/login; POST /api/auth/logout; GET /api/me | AuthFlowIT, AuthServiceTest, SecurityHardeningIT, LoginRateLimiterTest, AddressRateLimitIT, TrustedProxyIT, login.test.tsx, http-auth-service.test.ts |
| UC-02 | Change password | FR-01 | /account; forced password screen (shown by the app shell; screenshot `02-forced-password-change.png`) | POST /api/me/password; GET /api/me | UserAdminIT (password change tests), SecurityHardeningIT, PasswordChangeGateFilterTest, account.test.tsx |
| UC-03 | Manage courses and editions (create, correct year, delete unused) | FR-03 | /admin/editions | POST/GET/PUT /api/courses; GET /api/courses/{id}; POST/GET /api/courses/{id}/editions; GET/PUT/DELETE /api/editions/{id}; GET /api/editions/mine | CourseEditionIT, EditionLifecycleIT, EditionServiceTest, CourseServiceTest, EditionTest, SchemaConstraintsIT, edition-admin.test.tsx, http-edition-service.test.ts |
| UC-04 | Register students (and enrol, deactivate) | FR-04 | /admin/students | POST /api/users/students; GET /api/users; GET /api/users/{id}; POST /api/users/{id}/deactivate; POST /api/users/{id}/reactivate; GET/POST /api/editions/{id}/students; DELETE /api/editions/{id}/students/{studentId} | UserAdminIT, UserAdminServiceTest, EnrolmentIT, EnrolmentServiceTest, EditionEnrolmentTest, PasswordStorageIT, students-admin.test.tsx, http-student-service.test.ts, http-user-service.test.ts |
| UC-05 | Import students (Excel) | FR-05 | /admin/students (import) | POST /api/editions/{id}/students/import?dryRun= | StudentImportIT, StudentImportServiceTest, StudentSheetReaderTest, ImportRowValidatorTest, PasswordGeneratorTest, students-admin.test.tsx, http-student-service.test.ts |
| UC-06 | Manage milestones and deadlines | FR-06 | /admin/editions | GET/POST /api/editions/{id}/milestones; PUT/DELETE /api/editions/{id}/milestones/{mid} | MilestoneIT, MilestoneServiceTest, MilestoneTest, edition-admin.test.tsx, http-edition-service.test.ts |
| UC-07 | Manage criteria, weights, scale | FR-07 | /admin/editions (read-only when `locked`) | GET/POST/PUT /api/editions/{id}/criteria; PUT/DELETE /api/editions/{id}/criteria/{cid} | CriterionIT, CriterionLockIT, CriterionServiceTest, CriterionTest, SchemaConstraintsIT, edition-admin.test.tsx, http-edition-service.test.ts |
| UC-08 | Create professors, set admin | FR-02 | /admin/professors | POST /api/users/professors; PUT /api/users/{id}/admin; GET /api/professors | AdminProfessorIT, UserAdminServiceTest, SchemaConstraintsIT, AdminBootstrapTest, professors-admin.test.tsx, http-user-service.test.ts |
| UC-09 | Reassign supervisor | FR-10 | /professor/project (supervisor reassignment card) | PUT /api/projects/{id}/supervisor; GET /api/projects/{id}/events | SupervisorReassignIT, SupervisorServiceTest, project-detail.test.tsx, SupervisorSchedulingRaceIT, http-project-service.test.ts |
| UC-10 | Read login audit | FR-02, NFR-06 | /admin/login-activity | GET /api/admin/audit/logins?page=&size= | LoginAuditIT, LoginAuditServiceTest, AuthServiceTest, TrustedProxyIT, login-activity.test.tsx, AuditRetentionIT, AuditRetentionConfiguredIT, AuditRetentionJobTest, http-audit-service.test.ts |
| UC-11 | Submit / revise proposal | FR-08 | /student/proposal; /student | POST /api/projects; PUT /api/projects/{id}; GET /api/projects/mine; GET /api/projects/candidates?editionId= | WorkflowLifecycleIT.groupRulesAreEnforced, WorkflowLifecycleIT.changesRequestedCanBeEditedAndResubmitted, ProjectTest, proposal-form.test.tsx, student-dashboard.test.tsx, http-project-service.test.ts |
| UC-12 | Evaluate proposal (approve, reject, request changes) | FR-09, FR-20 | /professor/proposal-review; /professor | POST /api/projects/{id}/evaluation; POST /api/projects/{id}/decision; GET /api/projects?states=; GET /api/projects/{id} | WorkflowLifecycleIT.decisionsAreValidated, WorkflowLifecycleIT.rejectingAProposalFreesItsStudents, ProjectWorkflowTest, ProjectPolicyTest, proposal-review.test.tsx, professor-dashboard.test.tsx, http-project-service.test.ts |
| UC-13 | Assign supervisor | FR-10 | /professor/proposal-review | POST /api/projects/{id}/decision; GET /api/professors | WorkflowLifecycleIT.fullLifecycleFromProposalToClosed, WorkflowLifecycleIT.decisionsAreValidated, ProjectTest, proposal-review.test.tsx |
| UC-14 | Submit intermediate deliverable | FR-11 | /student/project/deliverable; /student/project | POST /api/projects/{id}/deliverables; GET /api/projects/{id}/deliverables; GET /api/deliverables/{id}/download | DeliverableAccessIT, DeliverableFileNameTest, WorkflowLifecycleIT.submissionsAreRefusedUntilTheProjectHasASupervisor, deliverable-submission.test.tsx, http-deliverable-service.test.ts |
| UC-15 | Submit final deliverable (deadline enforced) | FR-13 | /student/project/deliverable | POST /api/projects/{id}/deliverables | WorkflowLifecycleIT.finalSubmissionIsBlockedAfterTheDeadlineButIntermediateOnesAreOnlyFlaggedLate, WorkflowLifecycleIT.finalSubmissionDirectlyAfterApprovalPassesThroughInProgress, MilestoneTest, deliverable-submission.test.tsx, http-deliverable-service.test.ts |
| UC-16 | Acknowledge / comment deliverable | FR-12 | /professor/deliverable-review | GET /api/deliverables/awaiting-review; GET /api/deliverables/{id}/review; POST /api/deliverables/{id}/acknowledge; POST /api/deliverables/{id}/comments | DeliverableAccessIT.onlyTheSupervisorOfThisProjectReviews, DeliverableAccessIT.theSupervisorSeesWhatIsWaitingForReview, WorkflowLifecycleIT.supervisedProjectsShowWhatNeedsAttention, deliverable-review.test.tsx, http-deliverable-service.test.ts |
| UC-17 | Schedule defence (jury of 3) | FR-14 | /professor/defence-scheduling | PUT/GET /api/projects/{id}/defence; GET /api/defences; GET /api/defences/jury; GET /api/professors | WorkflowLifecycleIT.theJuryHasExactlyThreeDistinctProfessors, WorkflowLifecycleIT.aProfessorCannotBeDoubleBooked, DefenceSchedulingConcurrencyIT, DefenceTest, SupervisorSchedulingRaceIT, defence-scheduling.test.tsx, http-defence-service.test.ts |
| UC-18 | Record session (attendance, times, behaviour) | FR-15 | /professor/defence-session | GET/PUT /api/projects/{id}/session; POST /api/projects/{id}/session/close | WorkflowLifecycleIT.theSessionNeedsAStudentAndAJuryMemberPresentToClose, WorkflowLifecycleIT.sessionRecordsAreCheckedAgainstTheProject, DefenceTest, defence-session.test.tsx, http-defence-service.test.ts |
| UC-19 | Grade students per criterion | FR-16, FR-17 | /professor/grading | GET /api/projects/{id}/grading; PUT /api/projects/{id}/grading/scores; POST /api/projects/{id}/grading/submit; GET /api/projects/{id}/grades | WorkflowLifecycleIT.scoresAreValidatedAndASubmittedSheetIsLocked, WorkflowLifecycleIT.gradingIsRefusedUntilTheCriteriaWeightsAddUpTo100, GradeCalculatorTest, CriterionLockIT, HistoryImmutabilityIT, grading-sheet.test.tsx, http-grading-service.test.ts |
| UC-20 | Get minutes PDF | FR-18 | /professor/minutes | GET /api/projects/{id}/minutes; GET /api/projects/{id}/minutes.pdf | MinutesPdfIT, CriterionLockIT.theMinutesKeepTheirCriteriaAfterAnAttemptedChange, PdfMinutesRendererLayoutTest, minutes-preview.test.tsx, minutes-service.test.ts, http-minutes-service.test.ts |
| UC-21 | Close project | FR-19, FR-20 | /professor/minutes | POST /api/projects/{id}/close | MinutesPdfIT.closingNeedsTheProjectToBeGradedAndTheRightPeople, WorkflowLifecycleIT.fullLifecycleFromProposalToClosed, minutes-preview.test.tsx, http-minutes-service.test.ts |
| UC-22 | View project and history | FR-21, FR-20, FR-08 | /student/project; /professor/project; /student; /professor | GET /api/projects/{id}; GET /api/projects/{id}/events; GET /api/projects/mine; GET /api/projects/supervised | WorkflowLifecycleIT.fullLifecycleFromProposalToClosed, HistoryImmutabilityIT.projectEventsAreAppendOnly, ProjectPolicyTest, project-detail.test.tsx, http-project-service.test.ts |
| UC-23 | Compare editions | FR-22 | /professor/comparison | GET /api/courses/{id}/editions/comparison; GET /api/editions/mine | EditionComparisonIT, EditionComparisonServiceTest, edition-comparison.test.tsx, http-edition-service.test.ts |
| UC-24 | See own final grade (after the project is closed) | FR-17 | /student/project ("Your final grade") | GET /api/projects/{id}/my-grade | MyGradeIT, MyGradeServiceTest, project-detail.test.tsx, http-project-service.test.ts |

## FR to UC (reverse view)

| Requirement | Use cases |
|---|---|
| FR-01 | UC-01, UC-02 |
| FR-02 | UC-08, UC-10 |
| FR-03 | UC-03 |
| FR-04 | UC-04 |
| FR-05 | UC-05 |
| FR-06 | UC-06 |
| FR-07 | UC-07 |
| FR-08 | UC-11, UC-22 |
| FR-09 | UC-12 |
| FR-10 | UC-09, UC-13 |
| FR-11 | UC-14 |
| FR-12 | UC-16 |
| FR-13 | UC-15 |
| FR-14 | UC-17 |
| FR-15 | UC-18 |
| FR-16 | UC-19 |
| FR-17 | UC-19, UC-24 |
| FR-18 | UC-20 |
| FR-19 | UC-21 |
| FR-20 | UC-12, UC-21, UC-22 |
| FR-21 | UC-22 |
| FR-22 | UC-23 |
| NFR-05 | UC-01 |
| NFR-06 | UC-10 |

Requirements with no use case in the diagram: NFR-01, NFR-02, NFR-03, NFR-04, NFR-07 (all non-functional).
