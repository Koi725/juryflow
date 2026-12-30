# API

REST over JSON. Base path `/api`. The shapes of the project, deliverable, defence, grading and minutes responses follow the client's mock services and types (`client/src/services`, `client/src/types`); where they differ, it is listed under [Deviations from the client mock](#deviations-from-the-client-mock). Rules behind the endpoints are in [domain.md](domain.md).

## Conventions

- **Authentication.** `POST /api/auth/login` returns a token; send it as `Authorization: Bearer <token>`. Only login and `GET /api/health` need no token. No token or an invalid, expired or revoked one: 401.
- **Forced password change.** While `mustChangePassword` is true, every endpoint except `GET /api/me`, `POST /api/me/password` and `POST /api/auth/logout` answers 403 `PASSWORD_CHANGE_REQUIRED`.
- **Who** columns use: *admin* = administrator professor, *professor* = any professor (admins included), *student*, *member* = student in the project's group, *supervisor* = supervisor of this project, *jury* = jury member of this project's defence. Role is checked first, then the relationship, in the service layer. A wrong role or relationship is 403, even for ids that do not exist where the role check alone decides.
- **Dates.** Instants are ISO-8601 UTC strings (`2026-06-18T10:00:00Z`).
- **Numbers.** Weights, scores and grades are JSON numbers with up to two decimals. Ids are numbers.
- **Errors.** Every error has this body (`fieldErrors` is empty unless `code` is `VALIDATION_FAILED`):

```json
{ "timestamp": "...", "status": 409, "error": "Conflict", "code": "ILLEGAL_TRANSITION",
  "message": "A project in state PROPOSED cannot move to APPROVED", "path": "/api/projects/7/decision",
  "fieldErrors": [ { "field": "comment", "message": "..." } ] }
```

- **Uploads.** `multipart/form-data`. Deliverables: up to 25 MB (configurable with `DELIVERABLE_MAX_SIZE`). The student import: up to 2 MB.
- **Client address.** Failed-login limits use the socket address. Behind a reverse proxy, `X-Forwarded-For` is read only when the direct peer matches `TRUSTED_PROXIES` (IPs or CIDRs, comma separated, default none); the header is then read from the right and the first address that is not a trusted proxy is the client. See [deployment.md](deployment.md).
- **CORS.** Origins from `CORS_ALLOWED_ORIGINS` (default `http://localhost:3000,app://juryflow`); the responses expose `Content-Disposition` and `Retry-After`.

## Error codes

| Status | `code` | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_FAILED` | Invalid input; see `fieldErrors` (field, message) |
| 400 | `BAD_REQUEST` | A business rule on the request itself (for example, wrong current password) |
| 400 | `MALFORMED_REQUEST` | Body is not valid JSON |
| 400 | `INVALID_PARAMETER` | Bad or missing query parameter, path value or multipart part |
| 401 | `UNAUTHORIZED` | No, invalid, expired or revoked token; wrong login |
| 403 | `FORBIDDEN` | Wrong role or relationship |
| 403 | `PASSWORD_CHANGE_REQUIRED` | The password must be changed first |
| 404 | `NOT_FOUND` | Unknown resource, or not part of the parent given in the path |
| 405 | `METHOD_NOT_ALLOWED` | |
| 409 | `CONFLICT` | Duplicate or data conflict (code, username, student number, edition, milestone name...) |
| 409 | `ILLEGAL_TRANSITION` | The workflow does not allow this move from the project's current state |
| 409 | `ALREADY_IN_PROJECT` | The student already belongs to a project of the edition |
| 409 | `PROJECT_NOT_OPEN` | Deliverables are only accepted in `SUPERVISOR_ASSIGNED` and `IN_PROGRESS` |
| 409 | `FINAL_DEADLINE_PASSED` | The final milestone's deadline passed |
| 409 | `ALREADY_ACKNOWLEDGED` | The deliverable was acknowledged; it cannot be replaced or acknowledged again |
| 409 | `SUPERSEDED` | The file was replaced by a newer version; use the current submission id |
| 409 | `NOT_SCHEDULABLE` | A defence can only be (re)scheduled from `FINAL_SUBMITTED` / `DEFENCE_SCHEDULED` |
| 409 | `JURY_DOUBLE_BOOKED` | A jury member has an overlapping defence |
| 409 | `SESSION_CLOSED` | The session is closed (or the project is not in `DEFENCE_SCHEDULED`) |
| 409 | `DEFENCE_NOT_SCHEDULED` | No defence yet |
| 409 | `DEFENCE_NOT_HELD` | The defence did not take place yet |
| 409 | `GRADING_NOT_OPEN` | Scores can only be written in `DEFENDED` |
| 409 | `CRITERIA_INCOMPLETE` | The edition's criteria weights do not add up to 100 |
| 409 | `EDITION_NOT_EMPTY` | The edition has enrolments, projects or submitted files and cannot be deleted |
| 409 | `SUPERVISOR_CHANGE_NOT_ALLOWED` | The supervisor can only change in `SUPERVISOR_ASSIGNED`, `IN_PROGRESS` or `FINAL_SUBMITTED` |
| 409 | `GRADE_NOT_AVAILABLE` | The final grade is published when the project is `CLOSED` |
| 409 | `CRITERIA_LOCKED` | A jury sheet of the edition was already submitted, so its criteria cannot be created, changed or deleted any more |
| 409 | `ALREADY_SUBMITTED` | This jury member's sheet is already submitted |
| 409 | `MINUTES_NOT_AVAILABLE` | The minutes exist after the defence session |
| 409 | `LAST_ADMIN` | The last active administrator cannot be removed |
| 413 | `PAYLOAD_TOO_LARGE` | File over the limit |
| 429 | `TOO_MANY_ATTEMPTS` | Too many failed logins; `Retry-After` gives the seconds |
| 503 | - | `GET /api/health` only: the database does not answer (body `{status:"DOWN", database:"DOWN"}`) |
| 500 | `INTERNAL_ERROR` | Unexpected; details are only in the server log |

## Health

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `GET /api/health` | anyone, no token | - | 200 `{status:"UP", database:"UP", version:"1.2.0"}` (`version` is the release in `pom.xml`; `dev` when the build info is missing); 503 `{status:"DOWN", database:"DOWN", version}` when a `select 1` on the database fails. Nothing else is reported (no host or error text). |

No other actuator or management endpoint exists; `/actuator/**` needs a token and is 404 even for admins. Used by the Docker healthchecks and by nginx/monitoring ([deployment.md](deployment.md)).

## Login audit

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `GET /api/admin/audit/logins?page=0&size=20` | admin | `size` 1 to 100 | `{items:[{id, userId\|null, username, success, failureReason\|null, address, at}], page, size, totalElements, totalPages}`, newest first; 400 for bad paging |

Rows are kept for `AUDIT_RETENTION_DAYS` days (default 365) and then deleted by a daily job, so the list reaches back at most that far. Every attempt on `POST /api/auth/login` is recorded: success, wrong password, unknown user, inactive user, and attempts blocked by the rate limiter (`failureReason`: `WRONG_PASSWORD`, `UNKNOWN_USER`, `INACTIVE_USER`, `RATE_LIMITED`). `username` is what was typed (cut at 100 characters); `userId` is null when no such user exists or the attempt was blocked before the lookup. `address` is the client address from the trusted-proxy resolver. Passwords are never stored. Requests that fail validation (blank fields) are not attempts and leave no row.

## Admin change log

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `GET /api/admin/audit/changes?personId=&kind=&from=&to=&page=0&size=20` | admin | all filters optional; `personId` is the admin who made the change; `kind` is one value from the list below; `from` and `to` are ISO-8601 instants (both inclusive, e.g. `2026-12-01T00:00:00Z`); `size` 1 to 100 | `{items:[{id, actorId, actorUsername, kind, targetType, targetId\|null, targetLabel\|null, summary, at}], page, size, totalElements, totalPages}`, newest first; 400 for bad paging, an unknown `kind`, or `from` after `to`; 403 for anyone who is not an administrator |

`kind`: `USER_CREATED`, `USER_DEACTIVATED`, `USER_REACTIVATED`, `ADMIN_GRANTED`, `ADMIN_REVOKED`, `PASSWORD_RESET`, `EDITION_CREATED`, `EDITION_UPDATED`, `EDITION_DELETED`, `MILESTONE_CHANGED`, `CRITERIA_CHANGED`, `ENROLMENT_CHANGED`, `STUDENT_IMPORT`.

A record is written when a change by an administrator succeeds (a failed or rolled-back change leaves none). It says who (`actorId`, `actorUsername`), what (`kind`, `targetType`, `targetId`, `targetLabel`), when (`at`) and a short before/after `summary` (up to 500 characters; never a password or token). Records are read-only: the API has no endpoint to change or delete them, and the database refuses `UPDATE` and `DELETE` on the table. They are removed only by the same daily job and the same `AUDIT_RETENTION_DAYS` setting as the login audit above.

## Auth and account

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `POST /api/auth/login` | anyone | `{username, password}` | `{token, tokenType:"Bearer", expiresAt, user}`; 401 on bad credentials; 429 after repeated failures |
| `POST /api/auth/logout` | logged in | - | 204; revokes the token |
| `GET /api/me` | logged in | - | `UserResponse` |
| `POST /api/me/password` | logged in | `{currentPassword, newPassword (8-72)}` | 204; 400 `BAD_REQUEST` if the current password is wrong or the new one is the same; signs out the other sessions; clears `mustChangePassword` |

`UserResponse`: `{id, username, fullName, email, role: STUDENT|PROFESSOR, admin, active, studentNumber, mustChangePassword}`.

## Users (admin)

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `POST /api/users/students` | admin | `{username, password, fullName, email, studentNumber}` | 201 `UserResponse` (must change password at first login); 409 duplicate username / number |
| `POST /api/users/professors` | admin | `{username, password, fullName, email, admin?}` | 201 `UserResponse` (must change password); 409 duplicate username |
| `PUT /api/users/{id}/admin` | admin | `{admin: boolean}` | `UserResponse`; 400 for a student or removing your own rights; 409 `LAST_ADMIN` |
| `GET /api/users?role&active&q&page&size` | admin | filters; `q` matches username, name, email, student number; `size` 1-100 | `{items, page, size, totalElements, totalPages}` |
| `GET /api/users/{id}` | admin | - | `UserResponse` |
| `POST /api/users/{id}/deactivate` | admin | - | `UserResponse`; 400 for your own account |
| `POST /api/users/{id}/reactivate` | admin | - | `UserResponse` |
| `GET /api/professors` | professor | - | `UserResponse[]` of active professors (to pick supervisors and jury members) |

## Courses, editions, enrolment (admin)

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `POST /api/courses` | admin | `{code, name}` | 201 `{id, code, name}`; 409 code taken |
| `GET /api/courses`, `GET /api/courses/{id}` | admin | - | course(s) |
| `PUT /api/courses/{id}` | admin | `{code, name}` | course; 409 code taken |
| `POST /api/courses/{id}/editions` | admin | `{academicYear: "2025/2026"}` | 201 `{id, courseId, courseCode, courseName, academicYear}`; 409 duplicate course + year |
| `GET /api/courses/{id}/editions` | admin | - | editions, newest year first |
| `GET /api/courses/{id}/editions/comparison` | professor (students 403) | - | See [Edition comparison](#edition-comparison); 404 for an unknown course |
| `GET /api/editions/{id}` | admin | - | edition |
| `PUT /api/editions/{id}` | admin | `{academicYear: "2025/2026"}` | edition; 400 `VALIDATION_FAILED` for a bad format; 409 when the course already has that year (the edition's own year is fine); 404 |
| `DELETE /api/editions/{id}` | admin | - | 204 and its (unused) milestones and criteria go with it; 409 `EDITION_NOT_EMPTY` if it has enrolments, projects (rejected ones included) or milestones with submitted files; 404 |
| `GET /api/editions/mine` | logged in | - | A student's enrolled editions; every edition for a professor |
| `GET /api/editions/{id}/students` | admin | - | `UserResponse[]` |
| `POST /api/editions/{id}/students` | admin | `{studentIds: [..]}` | `{enrolled: [ids], alreadyEnrolled: [ids]}`; idempotent; 400 for non-students |
| `DELETE /api/editions/{id}/students/{studentId}` | admin | - | 204; 404 if not enrolled |
| `POST /api/editions/{id}/students/import?dryRun=false` | admin | multipart `file` (.xlsx, columns `student_number`, `full_name`, `email`, `username`) | `{dryRun, committed, totalRows, created, skippedExisting, errors, rows:[{rowNumber, studentNumber, username, status: CREATED\|SKIPPED_EXISTING\|ERROR, message, initialPassword}]}`; all-or-nothing; 400 for an unusable file, 413 over 2 MB |

### Edition comparison

`GET /api/courses/{courseId}/editions/comparison` returns one entry per edition of the course, ordered by academic year (an edition without data is included with zeros):

```json
[ { "editionId": 7, "academicYear": "2025/2026", "students": 42,
    "projects": { "total": 14, "byState": { "PROPOSED": 1, "UNDER_EVALUATION": 0, "...": 0, "GRADED": 9, "CLOSED": 2 } },
    "approvalRate": 0.9286, "averageDaysToApproval": 3.25, "averageFinalGrade": 14.37,
    "gradeDistribution": [ {"label": "0–9.4", "count": 1}, {"label": "9.5–13.4", "count": 6},
                           {"label": "13.5–16.4", "count": 14}, {"label": "16.5–20", "count": 5} ] } ]
```

- `students`: enrolled students. `projects.total` counts every project, rejected ones included; `byState` has all 12 states (zero when empty).
- `approvalRate` = projects approved ÷ projects with an approve or reject decision (0 when none was decided; "changes requested" is not a decision). Range 0 to 1, four decimals.
- `averageDaysToApproval`: mean days from proposal creation to the first approval event, two decimals; `null` when nothing was approved.
- `averageFinalGrade`: mean of the stored final-grade snapshots (per student), two decimals; `null` without grades.
- `gradeDistribution`: always four buckets with these labels (en dash): below 9.5, 9.5 to below 13.5, 13.5 to below 16.5, 16.5 and above. Boundary values belong to the higher bucket.
- Five aggregate queries cover all editions of the course (no per-edition queries).

## Milestones and criteria (admin)

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `GET /api/editions/{id}/milestones` | admin | - | `[{id, editionId, name, description, deadline, position, type}]` |
| `POST /api/editions/{id}/milestones` | admin | `{name, description?, deadline, position?, type?: INTERMEDIATE\|FINAL}` | 201 milestone; 409 duplicate name or second `FINAL` |
| `PUT /api/editions/{id}/milestones/{mid}` | admin | same | milestone |
| `DELETE /api/editions/{id}/milestones/{mid}` | admin | - | 204 |
| `GET /api/editions/{id}/criteria` | admin | - | `{criteria:[{id, editionId, name, weight, scaleMin, scaleMax, position}], totalWeight, complete, locked}`; `locked` is true once a jury sheet of the edition was submitted |
| `POST /api/editions/{id}/criteria` | admin | `{name, weight, scaleMin, scaleMax, position?}` | 201 criterion; 400 if the total would exceed 100; 409 `CRITERIA_LOCKED` |
| `PUT /api/editions/{id}/criteria/{cid}` | admin | same | criterion; 409 `CRITERIA_LOCKED` |
| `PUT /api/editions/{id}/criteria` | admin | `{criteria:[...]}` the whole set | same as GET; 400 unless the weights add up to exactly 100; 409 `CRITERIA_LOCKED` |
| `DELETE /api/editions/{id}/criteria/{cid}` | admin | - | 204; 409 `CRITERIA_LOCKED` |

## Projects

`ProjectResponse` (the client's `ProjectDetail`): `{id, editionId, theme, summary, state, members:[{id, fullName}], supervisor:{id, fullName}|null, reviewComment, createdAt, updatedAt}`.

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `POST /api/projects` | student | `{editionId, theme (5-120), summary (30-1500), memberIds}`; the author is added if missing | 201 `ProjectResponse` in `PROPOSED`; 400 group rules (2-5 students, enrolled, free); 409 `ALREADY_IN_PROJECT` |
| `PUT /api/projects/{id}` | member | `{theme, summary, memberIds}` | `PROPOSED` again; 409 `ILLEGAL_TRANSITION` unless `CHANGES_REQUESTED` |
| `GET /api/projects/mine` | student | - | The caller's projects, newest first (a rejected one stays as history) |
| `GET /api/projects/candidates?editionId=` | student | - | Students `[{id, studentNumber, username, fullName, email, active}]` who can still join a group (plus the caller's own group after "changes requested") |
| `GET /api/projects?states=A,B` | professor | `states` optional; default `PROPOSED,UNDER_EVALUATION` (pending proposals) | `ProjectResponse[]` |
| `GET /api/projects/supervised` | professor | - | `[{project, awaitingReview, needsDefence}]` for projects the caller supervises |
| `GET /api/projects/{id}` | member or professor | - | `ProjectResponse` |
| `GET /api/projects/{id}/events` | member or professor | - | `[{id, projectId, at, actor:{id, fullName}, action, fromState, toState, comment}]`, newest first |
| `POST /api/projects/{id}/evaluation` | professor | - | `UNDER_EVALUATION`; 409 unless `PROPOSED` |
| `POST /api/projects/{id}/decision` | professor | `{decision: APPROVE\|REJECT\|REQUEST_CHANGES, comment, supervisorId}`; approve needs `supervisorId`, the others a comment of 5-1000 characters | Approve: `SUPERVISOR_ASSIGNED`; reject: `REJECTED` (students freed); request changes: `CHANGES_REQUESTED`; 409 unless `UNDER_EVALUATION` |
| `PUT /api/projects/{id}/supervisor` | admin | `{supervisorId}` | `ProjectResponse` with the new supervisor; 400 `VALIDATION_FAILED` (field `supervisorId`) unless the target is an active professor other than the current supervisor; 409 `SUPERVISOR_CHANGE_NOT_ALLOWED` unless the state is `SUPERVISOR_ASSIGNED`, `IN_PROGRESS` or `FINAL_SUBMITTED` (this includes a defence that was scheduled a moment earlier by a concurrent request: both calls take the same project lock and run one after the other); writes a history event, see below |
| `GET /api/projects/{id}/my-grade` | member (student) | - | `{studentId, finalGrade, scale: 20, closedAt}`: the caller's own grade from the final-grade snapshot, nothing about other students or individual jury members; 409 `GRADE_NOT_AVAILABLE` until `CLOSED` (or if there is no grade for the caller); 403 for everyone who is not a member; 404 |
| `POST /api/projects/{id}/close` | jury or admin | - | `MinutesResponse`, project `CLOSED`; 409 unless `GRADED` |

A supervisor change adds an event to `GET /api/projects/{id}/events` with `action: "SUPERVISOR_REASSIGNED"`, no states, and `comment: "from <old name> (#<id>) to <new name> (#<id>)"`. Review rights (acknowledge, comment, awaiting-review) follow the new supervisor immediately.

## Deliverables

`SubmissionResponse` (the client's `Submission` plus extras): `{id, projectId, milestoneId, version, submittedAt, submittedBy:{id, fullName}, fileName, fileSizeKb, sizeBytes, contentType, sha256, notes, status: SUBMITTED|ACKNOWLEDGED, late, comments:[{id, author, at, text}]}`. `id` is the id of the current file version; it changes when the deliverable is replaced.

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `GET /api/projects/{id}/deliverables` | member, supervisor, jury, admin | - | `[{milestone:{id, editionId, name, description, deadline, position, type}, submission\|null}]`, one per milestone |
| `POST /api/projects/{id}/deliverables` | member | multipart `file` (.pdf/.zip), `milestoneId`, `notes?` (up to 500) | 201 `SubmissionResponse`; replaces the previous file (new version). 400 bad file; 409 `PROJECT_NOT_OPEN`, `FINAL_DEADLINE_PASSED`, `ALREADY_ACKNOWLEDGED`; 413 |
| `GET /api/deliverables/{id}/download` | member, supervisor, jury, admin | - | The file (`Content-Disposition: attachment`, `nosniff`); any version id works |
| `GET /api/deliverables/awaiting-review` | professor | - | `[{project, milestone, submission}]` current, unacknowledged versions of projects the caller supervises |
| `GET /api/deliverables/{id}/review` | supervisor or admin | - | `{project, milestone, submission}` |
| `POST /api/deliverables/{id}/acknowledge` | supervisor | - | `SubmissionResponse`; 409 `ALREADY_ACKNOWLEDGED`, `SUPERSEDED` |
| `POST /api/deliverables/{id}/comments` | supervisor | `{text (3-1000)}` | `SubmissionResponse`; 409 `SUPERSEDED` |

## Defence and session

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `PUT /api/projects/{id}/defence` | supervisor or admin | `{date: "yyyy-mm-dd", time: "hh:mm" (UTC), room (2-60), durationMin (15-180), juryIds: [3 distinct professors]}` | `{projectId, startsAt, room, durationMin, jury:[{id, fullName}]}`; first time: `DEFENCE_SCHEDULED`; again: reschedule. 400 invalid or past; 409 `NOT_SCHEDULABLE`, `JURY_DOUBLE_BOOKED`, `SESSION_CLOSED` |
| `GET /api/projects/{id}/defence` | member or professor | - | The defence, or 204 if none |
| `GET /api/defences` | professor | - | `[{defence, project}]` all defences by start |
| `GET /api/defences/jury` | professor | - | The same, only where the caller is on the jury |
| `GET /api/projects/{id}/session` | jury, supervisor, admin | - | `{projectId, attendance:[{person, role: STUDENT\|JURY\|SUPERVISOR, present}], times:[{party, plannedMin, usedMin}], behaviour:[{student, note}], closed}`; before anything is saved: a default proposal |
| `PUT /api/projects/{id}/session` | jury | `{attendance:[{personId, role, present}], times:[{party, plannedMin, usedMin}], behaviour:[{studentId, note}]}` | The saved session; 409 `SESSION_CLOSED` |
| `POST /api/projects/{id}/session/close` | jury | same body | The session with `closed: true`; project `DEFENDED`. 400 unless a student and a jury member are present |

## Grading and minutes

| Endpoint | Who | Request | Response |
| --- | --- | --- | --- |
| `GET /api/projects/{id}/grading` | jury, supervisor, admin | - | `{projectId, projectTitle, projectState, criteria:[{id, editionId, name, weight, scaleMin, scaleMax}], scale:{min, max}, students, members:[{member, submitted, scores\|null}], callerId, complete}`. `scores` is `{studentId: {criterionId: score}}`, visible for the caller and for members who submitted |
| `PUT /api/projects/{id}/grading/scores` | jury | `{scores: {studentId: {criterionId: number\|null}}}` | The sheet; saves without locking. 409 `CRITERIA_INCOMPLETE`, `GRADING_NOT_OPEN`, `ALREADY_SUBMITTED`; 400 field `studentId-criterionId` for out-of-range or unknown cells |
| `POST /api/projects/{id}/grading/submit` | jury | same; every cell required | The sheet. The last of the three submissions moves the project to `GRADED` and stores the snapshot |
| `GET /api/projects/{id}/grades` | jury, supervisor, admin | - | `[{student, memberGrades:[number\|null], finalGrade}]`; from the snapshot once `GRADED`, otherwise from the visible sheets |
| `GET /api/projects/{id}/minutes` | jury, supervisor, admin | - | `MinutesResponse`: the client's `MinutesDocument` plus `durationMin`, `students:[{id, fullName, studentNumber}]` and `criteria:[{criterionId, name, weight, scaleMin, scaleMax, averages:[{student, average}]}]`; `official` is true once `GRADED`; 409 `MINUTES_NOT_AVAILABLE` before the defence |
| `GET /api/projects/{id}/minutes.pdf` | jury, supervisor, admin | - | `application/pdf` attachment of the same content with signature lines; `DRAFT` until `GRADED`. A4 portrait; the signature block sits at the bottom of the last page (see [domain.md](domain.md), Minutes) |

## Deviations from the client mock

| Where | Client mock | Server | Why |
| --- | --- | --- | --- |
| Create proposal | `ProposalInput` has no edition | `editionId` is required | The server holds many editions; the client has one "active" edition |
| `getMyProject` | one project or null | `GET /api/projects/mine` returns the list; the project the client wants is the first one that is not `REJECTED` | Students keep their rejected history; no null body |
| `getDefence` with no defence | `null` | 204 No Content | An empty 200 body is not valid JSON |
| `listCandidateMembers` | no argument | needs `?editionId=` | Same reason as above |
| Supervised projects | `listSupervisedBy` returns projects | returns `{project, awaitingReview, needsDefence}` | The supervisor's dashboard needs the pending actions |
| Deliverable submit | `{fileName, fileSizeKb, notes}` JSON | multipart with the real file | The server stores the file |
| Submission `id` | stable per milestone | id of the current file version, changes on replace | Versioning; reviews attach to a version |
| Deliverable replace | until acknowledged | same, plus every version is kept | |
| Milestone | `type: INTERMEDIATE\|FINAL` | same, plus `description`, `position`, and at most one `FINAL` per edition | The client already used `type`; batch 2 had none, added in migration V3 |
| Criteria and scale | one `GradingScale` per edition, criteria have only `weight` | every criterion has `scaleMin`/`scaleMax`; the sheet's `scale` is the fixed output scale 0-20 | Scores are normalised per criterion before weighting |
| Grade formula | weighted average of raw scores | weighted average of normalised scores, expressed on 0-20 | Identical results when all criteria use 0-20; correct when scales differ |
| Defence schedule | `ScheduleDefenceInput` with `date`, `time`, `room`, `durationMin`, `juryIds` | same; double-booking is a 409 `JURY_DOUBLE_BOOKED` (the mock returned a validation error) | The spec asks for a conflict status |
| Jury clash rule | any jury member busy at that time | same, checked with exact overlap; back-to-back is allowed | |
| Edition settings | `getSettings` returns milestones, criteria and scale together | separate admin endpoints; students and professors get what they need inside project, deliverable and grading responses | Reading edition configuration is admin-only (batch 2) |
| Score matrix | `ScoreMatrix` directly | wrapped as `{scores: ...}` | A JSON object body with named property |
| Validation errors | `ValidationError` with `fieldErrors` map | `fieldErrors` array `[{field, message}]` and `code: VALIDATION_FAILED` | Batch 1 error format |
| `UserResponse` | `{id, username, fullName, email, role, admin}` | adds `active`, `studentNumber`, `mustChangePassword` | |
| Evaluation | any professor | same: any professor starts and decides on a proposal | Kept from the mock |
| Project / defence reads | professors may read any project; students only their own | same | Kept from the mock |
| Criteria after grading | criteria can always be edited | locked with 409 `CRITERIA_LOCKED` after the first submitted jury sheet of the edition; the criteria list adds `locked` | Minutes and final grades must stay explainable |
| Edition update and delete | none | `PUT /api/editions/{id}`, `DELETE /api/editions/{id}` (409 `EDITION_NOT_EMPTY`) | Admin tasks the mock did not model |
| Own grade | none | `GET /api/projects/{id}/my-grade` | A student's view of the final grade, once the project is closed |
| Supervisor change | none | `PUT /api/projects/{id}/supervisor` | Admin correction before the defence is scheduled |
