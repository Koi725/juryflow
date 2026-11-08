# Glossary

Plain-language meaning of the terms used in JuryFlow, and where each one shows up in the app. Screen and button names are the ones on the screens. The rules behind the terms are in [domain.md](domain.md); the how-to is in the [user guide](user-guide.md).

## Courses and editions

**Course**
A subject taught at the university, with a unique code and a name (for example code `PROJ`, "Project course"). A course holds no students or projects by itself; its editions do. Appears in: *Administration > Editions* (Courses card, "New course"), the course picker of *Edition comparison*, the header of the minutes.

**Edition**
A course in one academic year. Everything else (students, milestones, criteria, projects, grades) belongs to exactly one edition and is never shared with another. The same course can have one edition per year, and no two editions of a course can have the same year. Appears in: *Editions*, *Students* ("Edition for enrolment and import"), the project detail ("Edition"), the minutes.

**Academic year**
Written `YYYY/YYYY` with two consecutive years, for example `2027/2028`. An administrator can correct it later ("Edit year"). Appears in: *Editions*.

**Enrolment**
The link between a student and an edition. Only enrolled students can be put in a group for that edition. A student can be enrolled in many editions, once each. Removing an enrolment does not delete the account. Appears in: *Students* ("Enrolled in this edition", "Enrol a student", "Remove") and in the Excel import, which enrols the students it lists.

## Milestones and deliverables

**Milestone**
A delivery point of an edition: a name, an optional description, a deadline (entered and shown in UTC) and a position in the list. Each project submits one file per milestone. Appears in: *Editions* ("Milestones and deadlines"), the student dashboard ("Milestones and deadlines"), *Submit deliverable*.

**Milestone type: Intermediate**
A milestone whose deadline only marks a late submission: the file is still accepted and shown as **late**. An edition can have any number of them. Shown as "Intermediate".

**Milestone type: Final**
The one milestone that ends the work phase. An edition has at most one. Its deadline is a hard limit: after it the final submission is refused. Submitting it moves the project to *Final submitted*. Shown as "Final (enforced)" in *Editions*.

**Deliverable**
The file a group submits for one milestone: a `.pdf` or a `.zip` of up to 25 MB, plus optional notes (up to 500 characters) for the supervisor. Appears in: *Submit deliverable*, the project detail ("Deliverables"), *Deliverable review*.

**Deliverable version**
Submitting again before the supervisor acknowledges replaces the current file with a new version (`v1`, `v2`, ...). Older versions stay stored and can still be downloaded by the people allowed to read the deliverable. Comments on earlier versions are kept. Appears in: *Submit deliverable* ("Current submission", column "Version").

**Late**
A flag on an intermediate deliverable submitted after its deadline. Shown as "late" in the project detail and in *Deliverable review*. A final deliverable cannot be late: it is refused instead.

**Comment and acknowledgement**
The supervisor can comment on a deliverable (3 to 1000 characters) and acknowledge it. Once acknowledged, it is read-only: the students can no longer replace it. Appears in: *Deliverable review* ("Send comment", "Acknowledge"), the student's *Submit deliverable* ("Supervisor comments").

## Proposals, groups and people

**Proposal**
The first step of a project: a theme (5 to 120 characters), a summary (30 to 1500 characters) and a group. One proposal per group. Appears in: student *Proposal*, professor *Proposal review*.

**Project**
What a proposal becomes: it has a group, a state, a supervisor once approved, deliverables, a defence, grades and a history. Appears in: the student dashboard ("My project"), *Project*, the professor dashboard.

**Group**
2 to 5 distinct students of the same edition, all enrolled and active, who work on one project. The student who creates the proposal is always a member. A student can be in only one active project per edition; a rejected proposal frees its students. Appears in: *Proposal* ("Group members"), the project detail ("Group").

**Student**
A person with a student number who is enrolled in editions and works in a group. Appears in: sign-in (role "Student"), *Students*.

**Professor**
A teaching staff account. A professor can evaluate proposals, supervise projects, sit on juries and read any project. Appears in: sign-in (role "Professor"), *Professors*.

**Admin flag (administrator)**
A flag set on a professor account, not a separate role. It adds the Administration menu (editions, students, professors, login activity), supervisor reassignment, and the right to schedule any defence and close any project. Shown as "Professor admin" in the account screen and "Administrator" in *Professors*. An administrator cannot remove their own rights, and the last active administrator cannot be removed.

**Supervisor**
The professor assigned to a project when the proposal is approved. The supervisor reviews and acknowledges deliverables and schedules the defence. It is an assignment on a project, not a role. Appears in: the project detail ("Supervisor"), the professor dashboard ("Supervised projects").

**Jury**
Exactly three different active professors chosen for one defence. They record the session and each one grades. The supervisor may be one of them. Jury member is an assignment on a defence, not a role. Appears in: *Defence scheduling and jury* ("Jury member 1 to 3"), the professor dashboard ("My juries").

## Defence and grading

**Defence**
The presentation of the project in front of the jury: a date, a start time (UTC), a room (or an online link), a planned duration (15 to 180 minutes) and the three jury members. A professor cannot be on two defences that overlap in time (back to back is fine). It can be rescheduled until the session is closed. Appears in: *Defence scheduling and jury*, the professor dashboard.

**Session record**
What the jury writes down about the defence: who was present (students, jury members, supervisor), the time used by each party against the time planned, and a behaviour note for each student. It can be saved any number of times and is closed once; closing needs at least one student and one jury member present. A closed record cannot be changed. Appears in: *Defence session record* ("Save record", "Close session").

**Criteria**
The list of things the jury scores, set per edition (for example "Report quality", "Presentation"). Each has a name, a weight and a scale. Appears in: *Editions* ("Assessment criteria"), the grading sheet.

**Weight**
How much a criterion counts, as a percentage. The weights of an edition must add up to exactly 100 before grading can start. Appears in: *Editions* ("Weight (%)", "Total"), the grading sheet.

**Scale**
The lowest and highest score allowed for one criterion (for example 0 to 20). Scores outside the scale are refused. Final grades are always shown on a fixed 0 to 20 scale. Appears in: *Editions* ("Scale", "Minimum", "Maximum"), the grading sheet.

**Grading sheet**
The table where one jury member enters a score for every student and every criterion. It can be saved as a draft; submitting it locks it. Each member sees their own sheet and the sheets of members who already submitted. Appears in: *Jury grading sheet* ("Save draft", "Submit my scores").

**Final grade**
Each student's own result, on a scale of 0 to 20: every jury member's weighted average of that student's scores, then the mean over the three members, rounded to two decimals. Two students of one group get different grades if they were scored differently. Once the project is graded it is stored and cannot change. The student sees only their own grade, after the project is closed. Appears in: *Jury grading sheet* ("Final grade"), *Minutes*, the student's *Project* ("Your final grade").

**Minutes**
The official record of the defence: course, edition, project, students, supervisor, jury, defence data, attendance, time used, behaviour notes, scores per criterion, final grades and signature lines. Shown on screen and downloadable as a PDF. Marked **Draft** until every jury member has submitted. Appears in: *Minutes* ("Download minutes PDF", "Print / save as PDF").

## Project states

The state is the project's current step. Names are the ones shown in the status badges.

| State | Meaning |
| --- | --- |
| Proposed | The proposal was submitted and waits for a professor |
| Under evaluation | A professor opened it and is deciding |
| Changes requested | The professor wants changes; the group edits and resubmits (back to Proposed) |
| Rejected | The proposal was refused; its students are free to propose again. End state |
| Approved | Accepted; passes at once to the next state |
| Supervisor assigned | A supervisor was chosen with the approval; deliverables can be submitted |
| In progress | The first deliverable was submitted |
| Final submitted | The final deliverable is in; the defence can be scheduled |
| Defence scheduled | Date, room and jury are set |
| Defended | The jury closed the session record; grading can start |
| Graded | All three jury members submitted their sheets; grades are final |
| Closed | The minutes were signed off and the project was closed; students can see their grade. End state |

**History**
Every action on a project (proposal, decision, comment, submission, acknowledgement, schedule, supervisor change, closing) is recorded with date, person, action and, for state changes, from-state and to-state. It is append-only: rows are never changed or deleted. Appears in: the project detail ("Action history"), *Proposal review* ("History").

## Account and safety terms

**Forced password change**
An account created by someone else (a student registered by an administrator, a student created by the Excel import, a professor created by an administrator) starts with a password it did not choose. At the first sign-in the app shows "Choose a new password" and nothing else works until it is changed. Appears in: the screen after the first sign-in; later changes in *My account* ("Change password").

**Criteria lock**
As soon as one jury member has submitted a grading sheet in an edition, the criteria of that edition can no longer be created, changed or deleted, so the minutes and final grades always describe the criteria that were really used. Saved but unsubmitted scores do not lock. To change criteria afterwards a new edition is needed. Appears in: *Editions* ("The criteria are locked").

**Login activity**
The administrator's list of sign-in attempts, newest first: when, username as typed, result and address. Passwords are never recorded. Rows are deleted after a retention period (365 days unless the server is configured otherwise). Appears in: *Administration > Login activity*.

**Initial password**
The password given to a new account by an administrator, or generated by the Excel import (12 random characters, shown once). It must be changed at the first sign-in.
