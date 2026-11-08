# Use cases

Source of the use-case list, actors and includes: `docs/diagrams/01-use-cases.puml` (24 use cases; the UC-IDs below are assigned in this pack in the order the diagram declares them, the diagram itself has no numbers). Preconditions, rules and exceptions come from `docs/domain.md` and `docs/api.md`; endpoints and screens are the ones in `docs/traceability.md`, re-checked on 2026-11-08 against the controllers, `client/src/app` and `client/src/components`.

Actors: Student, Professor, Supervisor, Jury Member, Admin. Professor is the general role; Supervisor, Jury Member and Admin are specialisations (Supervisor and Jury Member are assignments of a professor to one project; Admin is a professor with the admin flag).

The `Main flow` and `Alternative flows` headings are left empty for the author.

## Catalogue

| UC-ID | Name | Primary actor | Secondary actors | Related FRs |
|---|---|---|---|---|
| UC-01 | Log in | Student, Professor | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-01, NFR-05 |
| UC-02 | Change password | Student, Professor | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-01 |
| UC-03 | Manage courses and editions (create, correct year, delete unused) | Admin | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-03 |
| UC-04 | Register students (and enrol, deactivate) | Admin | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-04 |
| UC-05 | Import students (Excel) | Admin | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-05 |
| UC-06 | Manage milestones and deadlines | Admin | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-06 |
| UC-07 | Manage criteria, weights, scale | Admin | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-07 |
| UC-08 | Create professors, set admin | Admin | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-02 |
| UC-09 | Reassign supervisor | Admin | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-10 |
| UC-10 | Read login audit | Admin | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-02, NFR-06 |
| UC-11 | Submit / revise proposal | Student | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-08 |
| UC-12 | Evaluate proposal (approve, reject, request changes) | Professor | UC-13 Assign supervisor (include, on approve) | FR-09, FR-20 |
| UC-13 | Assign supervisor | Professor (as part of UC-12) | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-10 |
| UC-14 | Submit intermediate deliverable | Student | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-11 |
| UC-15 | Submit final deliverable (deadline enforced) | Student | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-13 |
| UC-16 | Acknowledge / comment deliverable | Supervisor | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-12 |
| UC-17 | Schedule defence (jury of 3) | Supervisor | Admin | FR-14 |
| UC-18 | Record session (attendance, times, behaviour) | Jury Member | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-15 |
| UC-19 | Grade students per criterion | Jury Member | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-16, FR-17 |
| UC-20 | Get minutes PDF | Supervisor, Jury Member | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-18 |
| UC-21 | Close project | Jury Member | Admin | FR-19, FR-20 |
| UC-22 | View project and history | Student, Professor | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-21, FR-20, FR-08 |
| UC-23 | Compare editions | Professor | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-22 |
| UC-24 | See own final grade (after the project is closed) | Student | none in the use-case diagram (`docs/diagrams/01-use-cases.puml`) | FR-17 |

CSV: [data/use-cases.csv](data/use-cases.csv)

---

## UC-01 Log in

- **Primary actor:** Student, Professor
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-01, NFR-05
- **Preconditions:**
  - The account exists and is active.
- **Trigger:** The user submits username and password on the login screen.
- **Postconditions:**
  - A bearer token is issued; only its SHA-256 hash is stored (`auth_tokens`, default lifetime `TOKEN_TTL` 8 h).
  - An `auth_events` row records the attempt (success or failure reason).
- **Business rules:**
  - Unknown user, wrong password and inactive user return the same 401 message.
  - Failed logins are limited to 5 per username and 20 per client address in 15 minutes; the limit applies even with the right password.
  - `mustChangePassword` is returned at login (see UC-02).
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | blank fields (no audit row) |
  | 401 | `UNAUTHORIZED` | bad credentials, inactive user |
  | 429 | `TOO_MANY_ATTEMPTS` | rate limit; `Retry-After` header |

- **Endpoints:** `POST /api/auth/login`; `POST /api/auth/logout`; `GET /api/me`
- **Screens:** `/login`

### Main flow


### Alternative flows


---

## UC-02 Change password

- **Primary actor:** Student, Professor
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-01
- **Preconditions:**
  - The user is logged in.
- **Trigger:** The user submits current and new password (or is sent to the password screen after login with `mustChangePassword`).
- **Postconditions:**
  - The password hash is replaced, `must_change_password` is cleared, the user's other sessions are signed out.
- **Business rules:**
  - New password: 8 to 72 characters and different from the current one.
  - While `mustChangePassword` is true every endpoint except `GET /api/me`, `POST /api/me/password`, `POST /api/auth/logout` answers 403.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `BAD_REQUEST` | wrong current password, or new equals current |
  | 400 | `VALIDATION_FAILED` | new password length |
  | 401 | `UNAUTHORIZED` | no or invalid token |
  | 403 | `PASSWORD_CHANGE_REQUIRED` | any other endpoint before the change |

- **Endpoints:** `POST /api/me/password`; `GET /api/me`
- **Screens:** `/account`; forced password screen (shown by the app shell; screenshot `02-forced-password-change.png`)

### Main flow


### Alternative flows


---

## UC-03 Manage courses and editions (create, correct year, delete unused)

- **Primary actor:** Admin
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-03
- **Preconditions:**
  - The caller is an administrator professor.
- **Trigger:** The admin creates or edits a course or edition, or deletes an edition.
- **Postconditions:**
  - Course or edition created/updated/deleted; deleting also removes the edition's unused milestones and criteria.
- **Business rules:**
  - Course `code` unique ignoring case.
  - Edition = course + academic year `YYYY/YYYY`, unique per course.
  - An edition can be deleted only with no enrolments, no projects (rejected ones count) and no submitted files.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | bad code, name or year format |
  | 403 | `FORBIDDEN` | not an admin |
  | 404 | `NOT_FOUND` | unknown course or edition |
  | 409 | `CONFLICT` | duplicate code or course + year |
  | 409 | `EDITION_NOT_EMPTY` | delete of a used edition |

- **Endpoints:** `POST/GET/PUT /api/courses`; `GET /api/courses/{id}`; `POST/GET /api/courses/{id}/editions`; `GET/PUT/DELETE /api/editions/{id}`; `GET /api/editions/mine`
- **Screens:** `/admin/editions`

### Main flow


### Alternative flows


---

## UC-04 Register students (and enrol, deactivate)

- **Primary actor:** Admin
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-04
- **Preconditions:**
  - The caller is an admin; the edition exists (for enrolment).
- **Trigger:** The admin fills the registration form, or enrols/removes existing students.
- **Postconditions:**
  - A student account exists (must change password at first login); enrolment rows are added or removed; accounts are deactivated, never deleted.
- **Business rules:**
  - Student number: letters and digits, up to 32, unique.
  - Username 3 to 64 characters, unique, case-sensitive.
  - Enrolling is idempotent; a non-student or unknown id rejects the whole request.
  - An admin cannot deactivate their own account.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | invalid fields; non-student enrolment |
  | 403 | `FORBIDDEN` | not an admin |
  | 404 | `NOT_FOUND` | unknown user, edition or enrolment |
  | 409 | `CONFLICT` | duplicate username or student number |

- **Endpoints:** `POST /api/users/students`; `GET /api/users`; `GET /api/users/{id}`; `POST /api/users/{id}/deactivate`; `POST /api/users/{id}/reactivate`; `GET/POST /api/editions/{id}/students`; `DELETE /api/editions/{id}/students/{studentId}`
- **Screens:** `/admin/students`

### Main flow


### Alternative flows


---

## UC-05 Import students (Excel)

- **Primary actor:** Admin
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-05
- **Preconditions:**
  - The caller is an admin; the edition exists.
- **Trigger:** The admin uploads an `.xlsx` file (dry run first, then commit).
- **Postconditions:**
  - With no error row: students created and enrolled, one-time initial passwords returned. With any error row: nothing written (`committed: false`).
- **Business rules:**
  - First sheet, header row, columns `student_number`, `full_name`, `email`, `username`; at most 500 rows and 2 MB.
  - Statuses per row: CREATED, SKIPPED_EXISTING, ERROR.
  - All-or-nothing; `dryRun=true` never writes.
  - Initial password: 12 random characters, shown once, never stored in clear text.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `(normal error body)` | unusable file: not .xlsx, unreadable, missing columns, no rows, too many rows |
  | 403 | `FORBIDDEN` | not an admin |
  | 404 | `NOT_FOUND` | unknown edition |
  | 413 | `PAYLOAD_TOO_LARGE` | file over 2 MB |

- **Endpoints:** `POST /api/editions/{id}/students/import?dryRun=`
- **Screens:** /admin/students (import)

### Main flow


### Alternative flows


---

## UC-06 Manage milestones and deadlines

- **Primary actor:** Admin
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-06
- **Preconditions:**
  - The caller is an admin; the edition exists.
- **Trigger:** The admin creates, edits or deletes a milestone.
- **Postconditions:**
  - The milestone is stored with name, description, deadline (UTC), type, position.
- **Business rules:**
  - Name unique per edition, ignoring case.
  - At most one `FINAL` milestone per edition; its deadline is a hard limit, intermediate ones only flag `late`.
  - Items are looked up by edition id and item id together.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | invalid fields |
  | 403 | `FORBIDDEN` | not an admin |
  | 404 | `NOT_FOUND` | unknown edition or milestone (or of another edition) |
  | 409 | `CONFLICT` | duplicate name or second FINAL |

- **Endpoints:** `GET/POST /api/editions/{id}/milestones`; `PUT/DELETE /api/editions/{id}/milestones/{mid}`
- **Screens:** `/admin/editions`

### Main flow


### Alternative flows


---

## UC-07 Manage criteria, weights, scale

- **Primary actor:** Admin
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-07
- **Preconditions:**
  - The caller is an admin; the edition exists; no jury sheet of the edition has been submitted.
- **Trigger:** The admin creates, edits, deletes or replaces criteria.
- **Postconditions:**
  - Criteria stored; `totalWeight` and `complete` updated.
- **Business rules:**
  - Weight > 0 and <= 100, two decimals; `scaleMin` < `scaleMax`.
  - A single create/update is refused if the total would exceed 100; replace-all needs exactly 100.
  - Locked after the first submitted jury sheet (service check and database trigger).
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | invalid field; total over 100; replace-all not equal to 100 |
  | 403 | `FORBIDDEN` | not an admin |
  | 404 | `NOT_FOUND` | unknown edition or criterion |
  | 409 | `CONFLICT` | duplicate name |
  | 409 | `CRITERIA_LOCKED` | a jury sheet was already submitted |

- **Endpoints:** `GET/POST/PUT /api/editions/{id}/criteria`; `PUT/DELETE /api/editions/{id}/criteria/{cid}`
- **Screens:** /admin/editions (read-only when `locked`)

### Main flow


### Alternative flows


---

## UC-08 Create professors, set admin

- **Primary actor:** Admin
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-02
- **Preconditions:**
  - The caller is an admin.
- **Trigger:** The admin creates a professor or toggles the admin flag.
- **Postconditions:**
  - Professor account created (must change password) or admin flag changed.
- **Business rules:**
  - The admin flag is valid only on professors (database check).
  - An admin cannot remove their own rights; the last active admin cannot be removed.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED / (not stated)` | student target, or own rights; api.md says 400 without a code for these |
  | 403 | `FORBIDDEN` | not an admin |
  | 404 | `NOT_FOUND` | unknown user |
  | 409 | `CONFLICT` | duplicate username |
  | 409 | `LAST_ADMIN` | removing the last active admin |

- **Endpoints:** `POST /api/users/professors`; `PUT /api/users/{id}/admin`; `GET /api/professors`
- **Screens:** `/admin/professors`

### Main flow


### Alternative flows


---

## UC-09 Reassign supervisor

- **Primary actor:** Admin
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-10
- **Preconditions:**
  - The caller is an admin.
  - Project state is SUPERVISOR_ASSIGNED, IN_PROGRESS or FINAL_SUBMITTED.
- **Trigger:** The admin picks another professor on the project page.
- **Postconditions:**
  - Supervisor replaced; history event `SUPERVISOR_REASSIGNED` with old and new name; review rights move to the new supervisor immediately.
- **Business rules:**
  - Target must be an active professor other than the current supervisor.
  - Not allowed once the defence is scheduled.
  - Takes the same project row lock as defence scheduling, so a reassignment racing a scheduling request on the same project runs before it (and the scheduling then sees the new supervisor) or after it (and is refused with 409).
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | field `supervisorId`: target invalid |
  | 403 | `FORBIDDEN` | not an admin |
  | 404 | `NOT_FOUND` | unknown project |
  | 409 | `SUPERVISOR_CHANGE_NOT_ALLOWED` | state outside the three allowed |

- **Endpoints:** `PUT /api/projects/{id}/supervisor`; `GET /api/projects/{id}/events`
- **Screens:** /professor/project (supervisor reassignment card)

### Main flow


### Alternative flows


---

## UC-10 Read login audit

- **Primary actor:** Admin
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-02, NFR-06
- **Preconditions:**
  - The caller is an admin.
- **Trigger:** The admin opens the login activity screen.
- **Postconditions:**
  - A page of login attempts, newest first (no state change).
- **Business rules:**
  - Every attempt on the login endpoint writes an append-only `auth_events` row; reasons WRONG_PASSWORD, UNKNOWN_USER, INACTIVE_USER, RATE_LIMITED.
  - Passwords are never stored; blank-field requests leave no row.
  - Rows older than AUDIT_RETENTION_DAYS (default 365) are deleted by a daily purge job; the table is otherwise append-only (trigger, migration V7).
  - `size` 1 to 100.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `(not stated)` | bad paging; api.md says 400 without a code |
  | 401 | `UNAUTHORIZED` | no token |
  | 403 | `FORBIDDEN` | not an admin |

- **Endpoints:** `GET /api/admin/audit/logins?page=&size=`
- **Screens:** `/admin/login-activity`

### Main flow


### Alternative flows


---

## UC-11 Submit / revise proposal

- **Primary actor:** Student
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-08
- **Preconditions:**
  - The caller is a student enrolled in the edition and not in another active project of it.
- **Trigger:** The student submits the proposal form (or edits it after CHANGES_REQUESTED).
- **Postconditions:**
  - Project created in PROPOSED (or returned to PROPOSED from CHANGES_REQUESTED); event written; the author is a member.
- **Business rules:**
  - Group of 2 to 5 distinct, enrolled, active students; one active project per student and edition (service + partial unique index).
  - Theme 5-120 characters, summary 30-1500.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | field errors; group rules |
  | 403 | `FORBIDDEN` | not a student / not a member |
  | 409 | `ALREADY_IN_PROJECT` | a member is already in a project of the edition |
  | 409 | `ILLEGAL_TRANSITION` | edit when not CHANGES_REQUESTED |

- **Endpoints:** `POST /api/projects`; `PUT /api/projects/{id}`; `GET /api/projects/mine`; `GET /api/projects/candidates?editionId=`
- **Screens:** `/student/proposal`; `/student`

### Main flow


### Alternative flows


---

## UC-12 Evaluate proposal (approve, reject, request changes)

- **Primary actor:** Professor
- **Secondary actors:** UC-13 Assign supervisor (include, on approve)
- **Related FRs:** FR-09, FR-20
- **Preconditions:**
  - The caller is a professor.
  - Project is PROPOSED (to start evaluation) or UNDER_EVALUATION (to decide).
- **Trigger:** The professor starts the evaluation, then records a decision.
- **Postconditions:**
  - APPROVE: SUPERVISOR_ASSIGNED. REJECT: REJECTED, students freed. REQUEST_CHANGES: CHANGES_REQUESTED. Each writes a `project_events` row.
- **Business rules:**
  - Reject and request-changes need a comment of 5 to 1000 characters.
  - Any professor may evaluate (kept from the mock).
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | comment missing or supervisor missing on approve |
  | 403 | `FORBIDDEN` | not a professor |
  | 404 | `NOT_FOUND` | unknown project |
  | 409 | `ILLEGAL_TRANSITION` | wrong state |

- **Endpoints:** `POST /api/projects/{id}/evaluation`; `POST /api/projects/{id}/decision`; `GET /api/projects?states=`; `GET /api/projects/{id}`
- **Screens:** `/professor/proposal-review`; `/professor`

### Main flow


### Alternative flows


---

## UC-13 Assign supervisor

- **Primary actor:** Professor (as part of UC-12)
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-10
- **Preconditions:**
  - UC-12 decision is APPROVE.
- **Trigger:** The approve decision carries a `supervisorId`.
- **Postconditions:**
  - The chosen professor is the project's supervisor; project SUPERVISOR_ASSIGNED.
- **Business rules:**
  - The supervisor must be a professor (entity rule `ProjectTest.theSupervisorMustBeAProfessor`).
  - Supervisor is an assignment on the project, not a role.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | approve without `supervisorId` |
  | 409 | `ILLEGAL_TRANSITION` | wrong state |

- **Endpoints:** `POST /api/projects/{id}/decision`; `GET /api/professors`
- **Screens:** `/professor/proposal-review`

### Main flow


### Alternative flows


---

## UC-14 Submit intermediate deliverable

- **Primary actor:** Student
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-11
- **Preconditions:**
  - The caller is a member of the project.
  - Project is SUPERVISOR_ASSIGNED or IN_PROGRESS.
- **Trigger:** The student uploads a file for an intermediate milestone.
- **Postconditions:**
  - A deliverable version is stored (sha256, size, bytes); first submission moves SUPERVISOR_ASSIGNED to IN_PROGRESS; `late` flagged after the deadline; resubmission adds a version.
- **Business rules:**
  - `.pdf` or `.zip`, up to 25 MB, content must start with `%PDF-` or `PK`; content type from the extension.
  - Not replaceable once acknowledged.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `INVALID_PARAMETER / (bad file)` | bad file or missing part |
  | 403 | `FORBIDDEN` | not a member |
  | 409 | `PROJECT_NOT_OPEN` | state not open for work |
  | 409 | `ALREADY_ACKNOWLEDGED` | replacing an acknowledged one |
  | 413 | `PAYLOAD_TOO_LARGE` | over the limit |

- **Endpoints:** `POST /api/projects/{id}/deliverables`; `GET /api/projects/{id}/deliverables`; `GET /api/deliverables/{id}/download`
- **Screens:** `/student/project/deliverable`; `/student/project`

### Main flow


### Alternative flows


---

## UC-15 Submit final deliverable (deadline enforced)

- **Primary actor:** Student
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-13
- **Preconditions:**
  - The caller is a member.
  - Project is SUPERVISOR_ASSIGNED or IN_PROGRESS.
- **Trigger:** The student uploads the file for the FINAL milestone.
- **Postconditions:**
  - Project moves to FINAL_SUBMITTED (via IN_PROGRESS if it was SUPERVISOR_ASSIGNED, two events).
- **Business rules:**
  - The final milestone's deadline is compared with the server clock only.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 409 | `FINAL_DEADLINE_PASSED` | after the deadline |
  | 409 | `PROJECT_NOT_OPEN` | state |
  | 413 | `PAYLOAD_TOO_LARGE` | size |
  | 403 | `FORBIDDEN` | not a member |

- **Endpoints:** `POST /api/projects/{id}/deliverables`
- **Screens:** `/student/project/deliverable`

### Main flow


### Alternative flows


---

## UC-16 Acknowledge / comment deliverable

- **Primary actor:** Supervisor
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-12
- **Preconditions:**
  - The caller is the supervisor of the project.
- **Trigger:** The supervisor opens a submitted deliverable.
- **Postconditions:**
  - A comment is added, or the deliverable is ACKNOWLEDGED and can no longer be replaced; history event written.
- **Business rules:**
  - Comment 3 to 1000 characters.
  - Reviews attach to the current version id.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 403 | `FORBIDDEN` | not the supervisor of this project |
  | 409 | `ALREADY_ACKNOWLEDGED` | acknowledging again |
  | 409 | `SUPERSEDED` | a newer version replaced it |
  | 400 | `VALIDATION_FAILED` | comment length |

- **Endpoints:** `GET /api/deliverables/awaiting-review`; `GET /api/deliverables/{id}/review`; `POST /api/deliverables/{id}/acknowledge`; `POST /api/deliverables/{id}/comments`
- **Screens:** `/professor/deliverable-review`

### Main flow


### Alternative flows


---

## UC-17 Schedule defence (jury of 3)

- **Primary actor:** Supervisor
- **Secondary actors:** Admin
- **Related FRs:** FR-14
- **Preconditions:**
  - The caller is the project's supervisor or an admin.
  - Project is FINAL_SUBMITTED or DEFENCE_SCHEDULED (reschedule).
- **Trigger:** The supervisor submits date, time, room, duration and three jury members.
- **Postconditions:**
  - Defence stored; first time: DEFENCE_SCHEDULED; again: rescheduled (event, no state change).
- **Business rules:**
  - Jury = exactly 3 distinct active professors.
  - No overlapping defence for a jury member (back-to-back allowed); jury rows are locked while scheduling.
  - Takes the project row lock first (shared with the supervisor reassignment), then the jury rows.
  - Room 2-60 characters, duration 15-180 minutes, not in the past, time in UTC.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | invalid or past date; jury not 3 distinct |
  | 403 | `FORBIDDEN` | not supervisor/admin |
  | 409 | `NOT_SCHEDULABLE` | wrong state |
  | 409 | `JURY_DOUBLE_BOOKED` | overlap |
  | 409 | `SESSION_CLOSED` | session already closed |

- **Endpoints:** `PUT/GET /api/projects/{id}/defence`; `GET /api/defences`; `GET /api/defences/jury`; `GET /api/professors`
- **Screens:** `/professor/defence-scheduling`

### Main flow


### Alternative flows


---

## UC-18 Record session (attendance, times, behaviour)

- **Primary actor:** Jury Member
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-15
- **Preconditions:**
  - The caller is a jury member of this defence.
  - Project is DEFENCE_SCHEDULED; session not closed.
- **Trigger:** The jury member saves or closes the session record.
- **Postconditions:**
  - Session saved any number of times; closing moves the project to DEFENDED and freezes the record.
- **Business rules:**
  - Closing needs at least one student and one jury member present.
  - Records are checked against the project's students and jury.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | nobody present; ids not of the project |
  | 403 | `FORBIDDEN` | not jury |
  | 409 | `SESSION_CLOSED` | closed, or project not DEFENCE_SCHEDULED |
  | 409 | `DEFENCE_NOT_SCHEDULED` | no defence yet |

- **Endpoints:** `GET/PUT /api/projects/{id}/session`; `POST /api/projects/{id}/session/close`
- **Screens:** `/professor/defence-session`

### Main flow


### Alternative flows


---

## UC-19 Grade students per criterion

- **Primary actor:** Jury Member
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-16, FR-17
- **Preconditions:**
  - The caller is one of the 3 jury members.
  - Project is DEFENDED; the edition's criteria weights add up to 100.
- **Trigger:** The jury member saves scores and submits the sheet.
- **Postconditions:**
  - Sheet locked on submit; when the third member submits, project becomes GRADED and an immutable `final_grades` snapshot is stored; criteria of the edition become locked.
- **Business rules:**
  - Every member scores every student on every criterion inside the criterion's scale.
  - Final grade = mean of the members' weighted grades on 0-20, rounded half-up to two decimals.
  - A member sees own sheet and submitted ones.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 400 | `VALIDATION_FAILED` | score out of range or unknown cell |
  | 403 | `FORBIDDEN` | not jury |
  | 409 | `GRADING_NOT_OPEN` | project not DEFENDED |
  | 409 | `CRITERIA_INCOMPLETE` | weights not 100 |
  | 409 | `ALREADY_SUBMITTED` | sheet already submitted |

- **Endpoints:** `GET /api/projects/{id}/grading`; `PUT /api/projects/{id}/grading/scores`; `POST /api/projects/{id}/grading/submit`; `GET /api/projects/{id}/grades`
- **Screens:** `/professor/grading`

### Main flow


### Alternative flows


---

## UC-20 Get minutes PDF

- **Primary actor:** Supervisor, Jury Member
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-18
- **Preconditions:**
  - The caller is jury, supervisor or admin of the project.
  - Project is DEFENDED, GRADED or CLOSED.
- **Trigger:** The user opens the minutes preview or downloads the PDF.
- **Postconditions:**
  - Minutes JSON or PDF returned (no state change); marked DRAFT until GRADED.
- **Business rules:**
  - A4 portrait; signature block at the bottom of the last page.
  - Contains course, edition, project, students, supervisor, jury, defence data, attendance, times, behaviour notes, per-criterion averages, final grades, signature lines.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 403 | `FORBIDDEN` | not jury/supervisor/admin |
  | 404 | `NOT_FOUND` | unknown project |
  | 409 | `MINUTES_NOT_AVAILABLE` | before the defence |

- **Endpoints:** `GET /api/projects/{id}/minutes`; `GET /api/projects/{id}/minutes.pdf`
- **Screens:** `/professor/minutes`

### Main flow


### Alternative flows


---

## UC-21 Close project

- **Primary actor:** Jury Member
- **Secondary actors:** Admin
- **Related FRs:** FR-19, FR-20
- **Preconditions:**
  - The caller is a jury member of the project or an admin.
  - Project is GRADED.
- **Trigger:** The user closes the project from the minutes screen.
- **Postconditions:**
  - Project CLOSED (terminal); minutes returned; the student's own grade becomes readable (UC-24).
- **Business rules:**
  - CLOSED is terminal.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 403 | `FORBIDDEN` | not jury/admin |
  | 409 | `ILLEGAL_TRANSITION` | project not GRADED |

- **Endpoints:** `POST /api/projects/{id}/close`
- **Screens:** `/professor/minutes`

### Main flow


### Alternative flows


---

## UC-22 View project and history

- **Primary actor:** Student, Professor
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-21, FR-20, FR-08
- **Preconditions:**
  - Logged in; a student must be a member, a professor may read any project.
- **Trigger:** The user opens a project page.
- **Postconditions:**
  - Project, deliverables, defence and history (newest first, with actor, from/to state, comment) are shown.
- **Business rules:**
  - History is append-only (database trigger); it records state changes and deliverable actions, not session saves or score drafts.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 401 | `UNAUTHORIZED` | no token |
  | 403 | `FORBIDDEN` | student who is not a member |
  | 404 | `NOT_FOUND` | unknown project |

- **Endpoints:** `GET /api/projects/{id}`; `GET /api/projects/{id}/events`; `GET /api/projects/mine`; `GET /api/projects/supervised`
- **Screens:** `/student/project`; `/professor/project`; `/student`; `/professor`

### Main flow


### Alternative flows


---

## UC-23 Compare editions

- **Primary actor:** Professor
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-22
- **Preconditions:**
  - The caller is a professor (students get 403).
- **Trigger:** The professor picks a course on the comparison screen.
- **Postconditions:**
  - Per edition: students, projects by state, approval rate, average days to approval, average final grade, grade distribution (no state change).
- **Business rules:**
  - Final grades come only from the immutable snapshots.
  - Approval rate = approved / (approved + rejected); changes requested is not a decision.
  - Four grade buckets: below 9.5, 9.5 to below 13.5, 13.5 to below 16.5, 16.5 and above.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 401 | `UNAUTHORIZED` | no token |
  | 403 | `FORBIDDEN` | student |
  | 404 | `NOT_FOUND` | unknown course |

- **Endpoints:** `GET /api/courses/{id}/editions/comparison`; `GET /api/editions/mine`
- **Screens:** `/professor/comparison`

### Main flow


### Alternative flows


---

## UC-24 See own final grade (after the project is closed)

- **Primary actor:** Student
- **Secondary actors:** none in the use-case diagram (`docs/diagrams/01-use-cases.puml`)
- **Related FRs:** FR-17
- **Preconditions:**
  - The caller is a student member of the project.
  - Project is CLOSED.
- **Trigger:** The student opens the project page.
- **Postconditions:**
  - The caller's own final grade, the scale (20) and the closing time are shown; nothing about other students or individual jury members.
- **Business rules:**
  - Value comes from the immutable `final_grades` snapshot.
- **Exceptions:**

  | HTTP | code | when |
  |---|---|---|
  | 403 | `FORBIDDEN` | not a member (professors and admins included) |
  | 404 | `NOT_FOUND` | unknown project |
  | 409 | `GRADE_NOT_AVAILABLE` | project not CLOSED, or no grade for the caller |

- **Endpoints:** `GET /api/projects/{id}/my-grade`
- **Screens:** /student/project ("Your final grade")

### Main flow


### Alternative flows

