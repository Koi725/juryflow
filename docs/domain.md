# Domain

Implemented so far: users (with student number), auth tokens, courses, editions, edition enrolment, milestones, criteria, and the Excel student import. Everything else below is the target design for later batches.

## Entities

| Entity | Notes |
| --- | --- |
| User | `STUDENT` or `PROFESSOR`; `is_admin` flag only valid on professors; `active` flag; `student_number` (unique, required for students) |
| AuthToken | SHA-256 hash of an opaque token, expiry, revoked flag |
| Course | Unique `code`, `name` |
| Edition | A course in an academic year (`2025/2026`); unique per course + year. Isolates all data below |
| EditionEnrolment | Links a student to an edition (`edition_students`); unique per edition + student |
| Milestone | Per edition: name, description, deadline, position. Intermediate deliverable deadlines and the final deadline |
| Criterion | Per edition: name, weight (percent), scale (min/max), position |
| Project | In an edition; students; state; assigned supervisor |
| Deliverable | Submission at a milestone, with supervisor comments |
| Defence | Scheduled date, jury of about 3 professors, session record |
| SessionRecord | Participants, time used per party, student behaviour |
| Score | One jury member, one student, one criterion |
| FinalGrade | One per student, computed |
| ProjectEvent | Audit row for every action and state transition |

Supervisor and jury member are assignments of a professor to a project, not roles.

## Administration rules (implemented)

All endpoints in this section are admin-only (administrator professor); the check is `AccessGuard.requireAdmin` in the service layer, so it runs before any lookup (a non-admin gets 403 even for ids that do not exist).

### Users

- A student always has a `student_number` (letters and digits, up to 32, unique). Professors have none. Enforced by the entity, by validation and by database constraints (`uq_users_student_number`, `ck_users_student_number_required`).
- Usernames are unique and case-sensitive: letters, digits, `.`, `_`, `-`, 3 to 64 characters.
- The admin registers students manually (username, initial password, full name, email, student number) or through the Excel import. Professors are not created through the API yet.
- Admins can deactivate and reactivate any user except themselves. A deactivated user cannot log in and their existing tokens stop working immediately. Accounts are never deleted.
- Any user can change their own password by giving the current one. The new one must differ and have 8 to 72 characters (BCrypt limit). All of the user's other sessions are signed out; the current one stays valid.

### Courses and editions

- Course `code` is unique ignoring case; `code` and `name` can be updated.
- An edition belongs to one course and one academic year (`YYYY/YYYY`); the pair is unique, so "same course, same year" cannot exist twice, while the same year in another course or another year in the same course are separate editions. Editions cannot be updated or deleted yet.
- Everything below hangs off an edition and is never shared between editions. Items are always looked up by edition id and item id together, so an item of edition A is a 404 through edition B.

### Enrolment

- Only students can be enrolled (professors get 400). A student can be in many editions, once each.
- Enrolling is idempotent: the response lists which ids were newly `enrolled` and which were `alreadyEnrolled`. Unknown ids or non-students reject the whole request and nothing is saved.
- Removing a student only removes the enrolment, not the account.

### Milestones

- Name (unique per edition, ignoring case), description (optional, up to 2000), deadline (instant, UTC) and `position` (1 or more).
- `position` is optional: on create the milestone goes after the last one; on update the current position is kept. Positions are not required to be unique; ties are listed by creation order.

### Criteria and weights

- Name (unique per edition, ignoring case), `weight` (more than 0, at most 100, two decimals), `scaleMin` < `scaleMax`, and `position` (same rules as milestones).
- The weights of an edition are percentages and must add up to **exactly 100** for grading to be allowed. Because criteria are edited one at a time:
  - creating or updating a single criterion is refused when the total would exceed 100;
  - `PUT /api/editions/{id}/criteria` replaces the whole set in one step and is refused unless the weights add up to exactly 100;
  - the list response carries `totalWeight` and `complete` (true only at exactly 100). The grading batch must refuse to start for an edition that is not `complete`.

### Excel import of students

`POST /api/editions/{id}/students/import` (multipart `file`, query `dryRun`).

- File: `.xlsx`, first sheet, header in the first row, at most 500 student rows, at most 2 MB. Required columns `student_number`, `full_name`, `email`, `username` (header names are case-insensitive, spaces count as `_`; extra columns are ignored; column order does not matter). Blank rows are ignored. Numeric cells keep their digits.
- Every row is validated with the same rules as manual registration. The report has one entry per row with the Excel row number and one status:
  - `CREATED`: a new student account (and enrolment);
  - `SKIPPED_EXISTING`: a student with that `student_number` already exists; no account is created or changed, but the student is added to the edition if not already in it (the message says which);
  - `ERROR`: invalid field, duplicate `student_number` or `username` inside the file (the later row is the error), or the username belongs to a different account.
- All-or-nothing: if any row is an `ERROR`, nothing is written (`committed: false`) and the report still lists every row, including the ones that would have succeeded. With `dryRun=true` nothing is ever written; the statuses show what a real import would do (`CREATED` means "would be created").
- A file that cannot be used at all (not `.xlsx`, unreadable, missing columns, no rows, too many rows, too large) is a 400 with a normal error body instead of a report.
- New accounts get a random 12-character initial password. It is returned once, in the `initialPassword` field of the `CREATED` rows of a committed import, and is never stored in clear text or logged. There is no forced password change yet.

## Workflow states

```
PROPOSED ──► UNDER_EVALUATION ──┬──► APPROVED ──► SUPERVISOR_ASSIGNED ──► IN_PROGRESS
     ▲                          ├──► REJECTED
     └──── CHANGES_REQUESTED ◄──┘

IN_PROGRESS ──► FINAL_SUBMITTED ──► DEFENCE_SCHEDULED ──► DEFENDED ──► GRADED ──► CLOSED
```

Allowed transitions:

| From | To |
| --- | --- |
| PROPOSED | UNDER_EVALUATION |
| UNDER_EVALUATION | APPROVED, REJECTED, CHANGES_REQUESTED |
| CHANGES_REQUESTED | PROPOSED |
| APPROVED | SUPERVISOR_ASSIGNED |
| SUPERVISOR_ASSIGNED | IN_PROGRESS |
| IN_PROGRESS | FINAL_SUBMITTED |
| FINAL_SUBMITTED | DEFENCE_SCHEDULED |
| DEFENCE_SCHEDULED | DEFENDED |
| DEFENDED | GRADED |
| GRADED | CLOSED |

`REJECTED` and `CLOSED` are terminal. The state machine is an enum with its allowed transitions; any other transition is refused. Every transition writes a `project_event` row (who, when, from, to, comment). The final submission is refused after the edition's deadline.

This list is the proposed first version and may change when the workflow batch is designed.

## Grade formula

Configurable per edition (criteria, weights, scale). Default:

1. For each jury member and each student: weighted average of the criterion scores
   `member_grade = Σ(score_i × weight_i) / Σ(weight_i)`.
2. Final grade of the student: average of the `member_grade` values across jury members
   `final_grade = Σ(member_grade_j) / number_of_jury_members`.

Grades are individual: each student has their own scores. Editions are isolated but comparable because the same formula is applied to each edition's own criteria.
