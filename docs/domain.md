# Domain

Everything below is implemented: accounts, courses and editions, the project workflow with deliverables, defence, grading and minutes, and the security hardening. The endpoints are listed in [api.md](api.md).

## Entities

| Entity | Notes |
| --- | --- |
| User | `STUDENT` or `PROFESSOR`; `is_admin` flag only valid on professors; `active` flag; `student_number` (unique, required for students); `must_change_password` |
| AuthToken | SHA-256 hash of an opaque token, expiry, revoked flag |
| AuthEvent | Append-only login attempt: user (nullable), username typed, success or failure reason, address, time |
| Course | Unique `code`, `name` |
| Edition | A course in an academic year (`2025/2026`); unique per course + year. Isolates all data below |
| EditionEnrolment | Links a student to an edition (`edition_students`); unique per edition + student |
| Milestone | Per edition: name, description, deadline, position, `type` (`INTERMEDIATE` or `FINAL`; at most one final per edition) |
| Criterion | Per edition: name, weight (percent), scale (min/max), position |
| Project | In an edition; state; assigned supervisor; review comment |
| ProjectMember | A student in the group. `active` members occupy the student; a partial unique index allows one active project per student and edition |
| ProjectEvent | Append-only audit row for every action and state transition (a database trigger refuses updates and deletes) |
| Deliverable | One row per submitted file version of a project milestone: `kind`, `version`, file name, content type, size, SHA-256, the bytes (`bytea`), notes, late flag |
| DeliverableReview | A supervisor acknowledgement or comment on one deliverable version |
| Defence | One per project: start, duration, room, scheduled by |
| DefenceJury | The three jury members of a defence (distinct professors) |
| DefenceSession | Attendance, time used per party, behaviour note per student, closed flag |
| Grade | One score: defence + jury member + student + criterion (unique) |
| JurySubmission | Locks a jury member's sheet |
| FinalGrade | Immutable snapshot per student, written when the project becomes `GRADED` (with each member's grade); a trigger refuses changes |

Supervisor and jury member are assignments of a professor to a project, not roles.

## Administration rules (implemented)

All endpoints in this section are admin-only (administrator professor); the check is `AccessGuard.requireAdmin` in the service layer, so it runs before any lookup (a non-admin gets 403 even for ids that do not exist).

### Users

- A student always has a `student_number` (letters and digits, up to 32, unique). Professors have none. Enforced by the entity, by validation and by database constraints (`uq_users_student_number`, `ck_users_student_number_required`).
- Usernames are unique and case-sensitive: letters, digits, `.`, `_`, `-`, 3 to 64 characters.
- The admin registers students manually (username, initial password, full name, email, student number) or through the Excel import. Professors are not created through the API yet.
- Admins can deactivate and reactivate any user except themselves. A deactivated user cannot log in and their existing tokens stop working immediately. Accounts are never deleted.
- Any user can change their own password by giving the current one. The new one must differ and have 8 to 72 characters (BCrypt limit). All of the user's other sessions are signed out; the current one stays valid. Changing it also clears `must_change_password`.
- The admin can create professor accounts (optionally administrators) and set or remove the administrator flag of a professor. An admin cannot remove their own rights, and the last active administrator cannot be removed.

### Courses and editions

- Course `code` is unique ignoring case; `code` and `name` can be updated.
- An edition belongs to one course and one academic year (`YYYY/YYYY`); the pair is unique, so "same course, same year" cannot exist twice, while the same year in another course or another year in the same course are separate editions. An admin can correct the academic year (`PUT /api/editions/{id}`, same format rule, pair stays unique). An edition can be deleted only while it was never used: no enrolments, no projects (a rejected proposal counts) and no submitted files, otherwise 409 `EDITION_NOT_EMPTY`; its unused milestones and criteria are removed with it.
- Everything below hangs off an edition and is never shared between editions. Items are always looked up by edition id and item id together, so an item of edition A is a 404 through edition B.

### Enrolment

- Only students can be enrolled (professors get 400). A student can be in many editions, once each.
- Enrolling is idempotent: the response lists which ids were newly `enrolled` and which were `alreadyEnrolled`. Unknown ids or non-students reject the whole request and nothing is saved.
- Removing a student only removes the enrolment, not the account.

### Milestones

- Name (unique per edition, ignoring case), description (optional, up to 2000), deadline (instant, UTC), `type` (`INTERMEDIATE` by default, or `FINAL`) and `position` (1 or more).
- An edition has at most one `FINAL` milestone; its deadline is a hard limit for the final submission (see Deliverables). Intermediate milestones only flag a late submission.
- `position` is optional: on create the milestone goes after the last one; on update the current position is kept. Positions are not required to be unique; ties are listed by creation order.

### Criteria and weights

- Name (unique per edition, ignoring case), `weight` (more than 0, at most 100, two decimals), `scaleMin` < `scaleMax`, and `position` (same rules as milestones).
- The weights of an edition are percentages and must add up to **exactly 100** for grading to be allowed. Because criteria are edited one at a time:
  - creating or updating a single criterion is refused when the total would exceed 100;
  - `PUT /api/editions/{id}/criteria` replaces the whole set in one step and is refused unless the weights add up to exactly 100;
  - the list response carries `totalWeight` and `complete` (true only at exactly 100). The grading batch must refuse to start for an edition that is not `complete`.
- **Locked after grading.** As soon as one jury member of any project in the edition has submitted a sheet, the edition's criteria are frozen: create, update, delete and replace-all answer 409 `CRITERIA_LOCKED`, and the list response carries `locked: true`. Saved but unsubmitted scores do not lock. The lock exists so that the minutes' per-criterion summary (names, weights, scales, averages) and the stored final grades always describe the criteria that were really used. It is enforced twice: in `CriterionService`, and by a database trigger on `criteria` (migration V5) that rejects insert, update and delete once a `jury_submissions` row exists for the edition. To change criteria after that, a new edition is needed.

### Excel import of students

`POST /api/editions/{id}/students/import` (multipart `file`, query `dryRun`).

- File: `.xlsx`, first sheet, header in the first row, at most 500 student rows, at most 2 MB. Required columns `student_number`, `full_name`, `email`, `username` (header names are case-insensitive, spaces count as `_`; extra columns are ignored; column order does not matter). Blank rows are ignored. Numeric cells keep their digits.
- Every row is validated with the same rules as manual registration. The report has one entry per row with the Excel row number and one status:
  - `CREATED`: a new student account (and enrolment);
  - `SKIPPED_EXISTING`: a student with that `student_number` already exists; no account is created or changed, but the student is added to the edition if not already in it (the message says which);
  - `ERROR`: invalid field, duplicate `student_number` or `username` inside the file (the later row is the error), or the username belongs to a different account.
- All-or-nothing: if any row is an `ERROR`, nothing is written (`committed: false`) and the report still lists every row, including the ones that would have succeeded. With `dryRun=true` nothing is ever written; the statuses show what a real import would do (`CREATED` means "would be created").
- A file that cannot be used at all (not `.xlsx`, unreadable, missing columns, no rows, too many rows, too large) is a 400 with a normal error body instead of a report.
- New accounts get a random 12-character initial password. It is returned once, in the `initialPassword` field of the `CREATED` rows of a committed import, and is never stored in clear text or logged. Imported accounts must change it at first login (`must_change_password`).

## Project workflow

States (names follow the client): `PROPOSED`, `UNDER_EVALUATION`, `CHANGES_REQUESTED`, `REJECTED`, `APPROVED`, `SUPERVISOR_ASSIGNED`, `IN_PROGRESS`, `FINAL_SUBMITTED`, `DEFENCE_SCHEDULED`, `DEFENDED`, `GRADED`, `CLOSED`.

```
PROPOSED ──► UNDER_EVALUATION ──┬──► APPROVED ──► SUPERVISOR_ASSIGNED ──► IN_PROGRESS
     ▲                          ├──► REJECTED
     └──── CHANGES_REQUESTED ◄──┘

IN_PROGRESS ──► FINAL_SUBMITTED ──► DEFENCE_SCHEDULED ──► DEFENDED ──► GRADED ──► CLOSED
```

Allowed transitions (12), and what causes each:

| From | To | Caused by |
| --- | --- | --- |
| (none) | PROPOSED | A student creates the proposal |
| PROPOSED | UNDER_EVALUATION | A professor starts the evaluation |
| UNDER_EVALUATION | APPROVED | Decision "approve" with a supervisor; immediately followed by the next row |
| UNDER_EVALUATION | REJECTED | Decision "reject" (comment required); the students are freed |
| UNDER_EVALUATION | CHANGES_REQUESTED | Decision "request changes" (comment required) |
| CHANGES_REQUESTED | PROPOSED | A group member edits and resubmits |
| APPROVED | SUPERVISOR_ASSIGNED | Part of the approval |
| SUPERVISOR_ASSIGNED | IN_PROGRESS | The first deliverable is submitted |
| IN_PROGRESS | FINAL_SUBMITTED | The deliverable of the `FINAL` milestone is submitted (before its deadline) |
| FINAL_SUBMITTED | DEFENCE_SCHEDULED | The supervisor or an admin schedules the defence |
| DEFENCE_SCHEDULED | DEFENDED | A jury member closes the session |
| DEFENDED | GRADED | The last of the three jury members submits their scores |
| GRADED | CLOSED | A jury member or an admin closes the project |

`REJECTED` and `CLOSED` are terminal. The state machine is one class (`ProjectWorkflow`: an enum plus the table above). The `Project` entity only changes state through it, and `ProjectWorkflowService.transition` is the single transactional method that validates the move, applies it and writes the `project_event` row. Any other move answers **409** with code `ILLEGAL_TRANSITION`. Actions that do not change the state (a comment, an acknowledgement, a reschedule) also write a `project_event` with no states.

**Supervisor reassignment** is such an action, not a transition. An admin can replace the supervisor (`PUT /api/projects/{id}/supervisor`) while the project is `SUPERVISOR_ASSIGNED`, `IN_PROGRESS` or `FINAL_SUBMITTED`, that is, while a supervisor exists and the defence is not scheduled yet; later it is 409 `SUPERVISOR_CHANGE_NOT_ALLOWED` (a scheduled defence has a jury and a time and the supervisor may have signed up for it). The new supervisor must be an active professor. The history gets a `SUPERVISOR_REASSIGNED` event naming the old and the new supervisor. The supervisor relationship is read from the project, so review rights move at once. Reassignment and defence scheduling take the same lock on the project row (`SELECT ... FOR UPDATE`, `ProjectAccess.loadForUpdate`) before they read its state, so on one project they run one after the other: either the reassignment commits first and the scheduling then sees the new supervisor (an old supervisor is refused with 403, an admin can still schedule), or the scheduling commits first and the reassignment is refused with 409 `SUPERVISOR_CHANGE_NOT_ALLOWED`. A defence is never scheduled while the supervisor changes under it.

A first submission of the `FINAL` milestone straight from `SUPERVISOR_ASSIGNED` passes through `IN_PROGRESS` (two events).

### Groups

- 2 to 5 distinct students, all enrolled in the project's edition and active. The author is always a member.
- A student can be in at most one active project per edition (enforced in the service and by a partial unique index). A rejected project frees its students, but stays in their history.
- After "changes requested" the group may be edited, including its members, when resubmitting.

### Deliverables

- One deliverable per milestone; each upload or replacement adds a version (`version` 1, 2, ...). Older versions stay stored and downloadable by those allowed to read them. The comments of earlier versions are kept on the milestone.
- Accepted: `.pdf` and `.zip`, at most 25 MB (`DELIVERABLE_MAX_SIZE`), the content must start with the matching signature (`%PDF-` or `PK`). The stored name has any path removed; the content type is derived from the extension, never taken from the client. The SHA-256 and exact size are stored and returned.
- Submissions are accepted only in `SUPERVISOR_ASSIGNED` and `IN_PROGRESS`. After the deadline of the `FINAL` milestone the final submission is refused (409 `FINAL_DEADLINE_PASSED`); an intermediate one is accepted and flagged `late`.
- The supervisor of the project can comment on a deliverable and acknowledge it. Once acknowledged it can no longer be replaced.
- Who can read the list and download the files: the group, the supervisor, the jury of the project and admins.

### Defence

- Scheduled by the supervisor of the project or an admin, after the final submission. It can be rescheduled until the session is closed.
- The jury is exactly 3 distinct, active professors. A professor cannot be double-booked: a jury member cannot sit on two defences whose time slots overlap (back to back is fine). Violations answer 409 `JURY_DOUBLE_BOOKED`. Scheduling first locks the project row (shared with the supervisor reassignment, see Workflow) and then the jury members' rows in id order, so concurrent schedulings cannot both pass the check and a reassignment cannot interleave with a scheduling. The supervisor is not forced off the jury and is not part of the clash check.
- The session (attendance with role STUDENT, JURY or SUPERVISOR; planned and used minutes per party; a behaviour note per student) is recorded by jury members. It can be saved any number of times and is closed once: closing needs at least one student and one jury member present, and moves the project to `DEFENDED`. A closed session cannot change.

### Grading

- Only the three jury members grade, only in `DEFENDED`, and only when the edition's criteria are complete (weights add up to exactly 100): otherwise 409 `CRITERIA_INCOMPLETE`.
- Every jury member scores every student on every criterion, each inside that criterion's scale. A sheet can be saved partially, and is locked by submitting it (which requires every score). One sheet per member; submitting twice answers 409 `ALREADY_SUBMITTED`.
- A member sees their own sheet and the sheets of members who already submitted. The supervisor and admins see only submitted sheets.
- When the last member submits, the project becomes `GRADED` in the same transaction and a `final_grades` snapshot (final grade plus each member's grade, per student) is stored. From then on grades are read from the snapshot, which cannot be changed.

### Minutes

- Available once the defence took place (`DEFENDED`, `GRADED`, `CLOSED`) to the jury, the supervisor and admins, as JSON and as a PDF (course, edition, project, students with numbers, supervisor, jury, defence data, attendance, time used, behaviour notes, per-criterion averages, final grades and signature lines). Layout of the PDF: A4 portrait with 50 pt margins; the title "Defence minutes" at the top of the first page (a `DRAFT` note under it until `GRADED`); the sections in this order: facts, Students, Attendance, Time used, Behaviour notes, Scores per criterion, Final grades; the signature block (heading and one signature line per jury member and for the supervisor) anchored at the bottom margin of the last page, on a page of its own when what precedes leaves no room for it. The layout is checked in tests with PDFBox text positions.
- They are marked `DRAFT` (`official: false`) until the project is `GRADED`; a draft shows the grades from the sheets submitted so far.

## Final grade for students

A student reads their own final grade with `GET /api/projects/{id}/my-grade` once the project is `CLOSED` (409 `GRADE_NOT_AVAILABLE` before: grades are final only after the minutes were signed off and the jury or an admin closed the project). The value comes from the immutable `final_grades` snapshot, never from live sheets, and the response holds only the caller's own grade, the scale (20) and the time the project was closed: no other student, no per-jury breakdown. Only students who are members of the project may ask (403 otherwise, professors and admins included: they use the grades and minutes endpoints).

## Login audit

Every login attempt writes an `auth_events` row (migration V6): the user (null when the name does not exist), the username as typed, success or failure with a reason, the client address (from the trusted-proxy resolver, see Security rules) and the time. The rows are append-only (database trigger), written in their own transaction so that failed and blocked attempts survive the rollback of the failed request, and a problem writing them is logged and never fails a login. Administrators read them newest first with `GET /api/admin/audit/logins`. Rows older than `AUDIT_RETENTION_DAYS` (default 365, at least 1; property `juryflow.audit.retention-days`) are deleted by a daily job (`AuditRetentionJob`, cron `juryflow.audit.purge-cron`, default 03:43 server time), based on the row's time. The table stays append-only for everything else: migration V7 changes its trigger so that an UPDATE is always refused and a DELETE is refused unless the transaction has set `juryflow.audit_purge` to `on` (`set_config(..., true)`, which ends with the transaction); only the purge job does that. A direct `DELETE` from any other session is still refused. The audit endpoint therefore reaches back at most that many days.

## Edition comparison

Editions are separate (own students, milestones, criteria, projects and grades) but comparable, because every edition is measured the same way. `GET /api/courses/{id}/editions/comparison` (any professor) returns per edition: enrolled students, projects by workflow state, approval rate, average days to approval, average final grade and the grade distribution. Definitions:

- **Decided proposal**: a project that has an `APPROVED` or `REJECTED` event in its history. `CHANGES_REQUESTED` is not a decision. Approval rate = approved ÷ decided.
- **Days to approval**: from `projects.created_at` to the first `APPROVED` event.
- **Final grades** come only from the immutable `final_grades` snapshots, so later changes elsewhere cannot alter the comparison. Grade buckets: below 9.5, 9.5 to below 13.5, 13.5 to below 16.5, 16.5 and above (on the 0 to 20 scale).
- Because criteria are frozen after the first submitted sheet (see Criteria), the grades of an edition always describe criteria that no longer change.

Technical documentation: diagrams are in [diagrams/](diagrams/README.md); requirement coverage is in [traceability.md](traceability.md).

## Grade formula

Per edition the criteria, their weights (percent, total 100) and their scales are configured. Grades are shown on a fixed output scale of 0 to 20 (`juryflow.grading.scale-min` / `scale-max`).

1. Normalise every score to its own criterion scale: `n_i = (score_i - min_i) / (max_i - min_i)`.
2. For each jury member and each student, the weighted average of the normalised scores, expressed on the output scale:
   `member_grade = out_min + (out_max - out_min) × Σ(n_i × weight_i) / Σ(weight_i)`.
   When every criterion is on the output scale this is simply `Σ(score_i × weight_i) / Σ(weight_i)`.
3. The final grade of the student is the mean of the member grades across the three jury members:
   `final_grade = Σ(member_grade_j) / number_of_jury_members`.

Rounding: the full precision is kept during the calculation; the member grades and the final grade are rounded half-up to two decimals only when shown and when stored. Grades are individual: each student has their own scores, so two students of one group get different grades. Editions are isolated but comparable because the same formula is applied to each edition's own criteria.

## Security rules

- **Forced password change.** Accounts created by someone else (admin-registered students, admin-created professors, imported students) have `must_change_password`. Login and `GET /api/me` return it. Until the password is changed every request except `GET /api/me`, `POST /api/me/password` and `POST /api/auth/logout` answers 403 with code `PASSWORD_CHANGE_REQUIRED`.
- **Login rate limiting.** Failed logins are counted per username (5 in 15 minutes) and per client address (20 in 15 minutes, higher because a campus network shares addresses). Beyond that, logins answer 429 `TOO_MANY_ATTEMPTS` with `Retry-After`, even with the right password. A successful login clears the username's counter. The state is in memory (lost on restart, not shared between server instances). The address is the socket address, unless the peer is listed in `TRUSTED_PROXIES` (IPs or CIDR ranges, comma separated; default none): then `X-Forwarded-For` is read from the right, skipping trusted proxies, and the first other address is the client. Entries to the left of that are supplied by the client and are ignored, a header from an untrusted peer is ignored, and a malformed header falls back to the socket address. Without this setting behind a proxy, all clients would share the proxy's counter.
- **Token cleanup.** A scheduled job (daily at 03:17 by default) deletes expired and revoked tokens.
- **CORS.** Allowed origins come from `CORS_ALLOWED_ORIGINS` (comma separated), default `http://localhost:3000,app://juryflow`. No credentials or cookies are used; the bearer token travels in the `Authorization` header.
- **Health.** `GET /api/health` is the only public endpoint besides login. It reports `UP`/`DOWN` for the service and the database (a `select 1`) and the release version (`pom.xml`, currently 1.1.0, written to `build-info.properties` at build time); nothing else; no actuator endpoints are exposed.
- **Authorization.** Every service method checks the role and then the caller's relationship to the project (member, supervisor, jury member of this defence, admin) before doing any work; `ProjectPolicy` holds these rules in one place.
- **Errors.** Every error is JSON with a stable `code` (see [api.md](api.md)).

## Architecture rules

`ArchitectureTest` (ArchUnit, on the compiled classes of `pt.ua.juryflow`, test classes excluded) enforces the layering of `AGENTS.md`:

| Rule | Test field or method |
| --- | --- |
| Controllers (`@RestController`) do not depend on any Spring Data repository | `controllersNeverCallRepositories` |
| Services (`@Service`) do not depend on controllers | `servicesDoNotDependOnControllers` |
| Public controller methods neither return nor accept JPA entities (return type, generic arguments, parameters) | `controllersDoNotExposeEntities` |
| Entities do not depend on controllers or on `..dto..` classes | `entitiesDoNotDependOnTheWebLayer`, `entitiesDoNotDependOnDtos` |
| Nothing outside `demo`, `importer` and `minutes` depends on them | `nothingDependsOnTheLeafFeatures` |
| Cycles between feature packages (the first package under `pt.ua.juryflow`) stay inside two documented groups | `featurePackageCyclesStayInsideTheDocumentedGroups` |

Feature packages are **not** free of cycles. Checked on the imports and on the compiled classes, the strongly connected groups are exactly these two (a new package in a cycle, or a cycle joining the two groups, fails the test; removing a cycle never does):

1. **`audit`, `auth`, `common`, `user`** (the account infrastructure): `auth` uses `audit` (`AuthService` writes `LoginAuditService` rows) and `audit` uses `auth` (`AccessGuard`, `AuthenticatedUser`); `auth` uses `user` (`AuthService`, `AuthToken` and `AccessGuard` need `User`, `Role`, `UserRepository`) and `user` uses `auth` (`AccessGuard`, `AuthenticatedUser`, `AuthTokenRepository`); `common` uses `auth` (`SecurityConfig` wires `BearerTokenFilter` and `PasswordChangeGateFilter`) and `auth` uses `common` (error types, `JsonErrorWriter`). The shared pieces (the caller's identity and the permission checks) live in `auth`, the entities they point at in `user`.
2. **`criterion`, `defence`, `deliverable`, `edition`, `grading`, `milestone`, `project`** (the project domain): the JPA associations point both ways between a project and the things around it (`Project`, `ProjectMember` to `Edition`; `Milestone`, `Criterion` to `Edition`; `Defence` to `Project`), and several services need an existence or relation check on another feature's repository: `EditionService` (delete is refused while `ProjectRepository`, `MilestoneRepository`, `CriterionRepository`, `DeliverableFileRepository` hold data of the edition), `ProjectAccess` and `ProjectService` (`DefenceRepository`, `DeliverableRepository`), `CriterionService` (`JurySubmissionRepository`, for the lock), `GradingService` (`ProjectAccess`, `DefenceRepository`, `CriterionService`), `DeliverableService` (`MilestoneRepository`, `ProjectAccess`).

Breaking these groups up would mean introducing interfaces or events between the features (or merging them); that was judged out of proportion for the problem and is not done. No rule was violated by the existing code, so no code was changed for the three layering rules.

## Demo data

With the Spring profile `demo` and `DEMO_PASSWORD` set (8 characters or more; there is no default), the server seeds once: course `PROJ`, edition `2026/2027` with three milestones (the last one `FINAL`) and four criteria (30/30/20/20, scale 0 to 20), professors `marta` (admin), `carlos`, `rui`, `sofia`, students `ana`, `bruno`, `carla`, `diogo`, `eva`, `filipe`, `gina`, `hugo`, and three projects: one `IN_PROGRESS` (ana, carla, diogo, supervised by carlos, first milestone submitted and commented), one `PROPOSED` and one `UNDER_EVALUATION`. All accounts use the demo password and are not forced to change it. The profile is off by default.
