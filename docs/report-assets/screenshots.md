# Screenshots

> **Note (version 1.2.0):** these facts were recorded for version 1.1.0, when the client was a Next.js app inside Electron. In 1.2.0 the client is a JavaFX desktop app (`client-fx/`) and the old client and Electron shell were removed. See [javafx-changes.md](javafx-changes.md) for what changed and the README for current test results.


Catalogue of `client/screenshots/final/` (21 files, produced by `client/scripts/capture-final.mjs`, api mode, demo backend, 1440 x 900) and `client/screenshots/e2e/` (41 files: 38 from the browser e2e `client/scripts/e2e.mjs`, 3 from the desktop e2e). Paths are relative to the repository root. CSV: [data/screenshots.csv](data/screenshots.csv).

How the columns were derived: screen and role come from the capture script (final) and from the file names and the step list in `docs/testing.md` (e2e). Captions describe the step named by the file; **the image contents were not individually inspected for this catalogue**. The demo users (ana, hugo, carlos, marta) are the accounts of the `demo` profile (`docs/domain.md`); in the e2e, rui, sofia and marta are the three jury members named in the file names. The related UC is the UC-ID of [use-cases.md](use-cases.md).

## client/screenshots/final/

| File | Screen | Role | Caption | Related UC |
|---|---|---|---|---|
| `client/screenshots/final/01-login.png` | Login | anonymous | Login form in api mode | UC-01 |
| `client/screenshots/final/02-forced-password-change.png` | Choose a new password | student created by the admin (must change password) | Dedicated password screen shown before any other screen | UC-02 |
| `client/screenshots/final/03-student-dashboard.png` | Student dashboard | student (ana, demo data) | Dashboard of a student with a project in progress | UC-22 |
| `client/screenshots/final/04-project-detail.png` | Project detail | student (ana) | Project page with state, members and history | UC-22 |
| `client/screenshots/final/05-deliverable-submission.png` | Submit deliverable | student (ana) | Deliverable submission screen | UC-14 |
| `client/screenshots/final/06-account.png` | My account | student (ana) | Account page with the change-password link | UC-02 |
| `client/screenshots/final/07-proposal-form.png` | Project proposal | student without a project (hugo) | Proposal form | UC-11 |
| `client/screenshots/final/08-professor-dashboard.png` | Professor dashboard | professor / supervisor (carlos) | Professor dashboard | UC-22 |
| `client/screenshots/final/09-proposal-review.png` | Proposal review | professor (carlos) | Proposal review screen | UC-12 |
| `client/screenshots/final/10-deliverable-review.png` | Deliverable review | supervisor (carlos) | Deliverable review screen | UC-16 |
| `client/screenshots/final/11-defence-scheduling.png` | Defence scheduling and jury | supervisor (carlos) | Scheduling form with jury selection | UC-17 |
| `client/screenshots/final/12-edition-comparison-professor.png` | Edition comparison | professor (carlos) | Edition comparison | UC-23 |
| `client/screenshots/final/13-defence-session.png` | Defence session record | jury member / admin (marta) | Session record screen | UC-18 |
| `client/screenshots/final/14-grading-sheet.png` | Jury grading sheet | jury member / admin (marta) | Grading sheet | UC-19 |
| `client/screenshots/final/15-minutes.png` | Jury minutes preview | jury member / admin (marta) | Minutes preview | UC-20 |
| `client/screenshots/final/16-edition-admin.png` | Edition administration | admin (marta) | Edition administration (editions, milestones, criteria) | UC-03 |
| `client/screenshots/final/17-students-admin.png` | Students administration | admin (marta) | Students administration | UC-04 |
| `client/screenshots/final/18-edition-comparison-admin.png` | Edition comparison | admin (marta) | Edition comparison as seen by the admin | UC-23 |
| `client/screenshots/final/19-professors-admin.png` | Professors | admin (marta) | Professors list and admin rights | UC-08 |
| `client/screenshots/final/20-login-activity.png` | Login activity | admin (marta) | Login audit list | UC-10 |
| `client/screenshots/final/21-project-detail-admin-supervisor.png` | Project detail with supervisor card | admin (marta) | Project page with the supervisor reassignment card | UC-09 |

## client/screenshots/e2e/

| File | Screen | Role | Caption | Related UC |
|---|---|---|---|---|
| `client/screenshots/e2e/01-admin-dashboard-server-connected.png` | Admin dashboard | admin | Admin dashboard with the server connection indicator | UC-01 |
| `client/screenshots/e2e/02-admin-students-registered-and-enrolled.png` | Students administration | admin | Two students registered and enrolled | UC-04 |
| `client/screenshots/e2e/03-student-forced-password-change.png` | Choose a new password | new student | Forced password change screen | UC-02 |
| `client/screenshots/e2e/04-student-dashboard-after-password-change.png` | Student dashboard | new student | Dashboard after the password change | UC-22 |
| `client/screenshots/e2e/05-student-proposal-form.png` | Project proposal | student | Proposal form | UC-11 |
| `client/screenshots/e2e/06-student-proposal-submitted.png` | Student dashboard / project | student | After the proposal is submitted | UC-11 |
| `client/screenshots/e2e/07-professor-proposal-approval.png` | Proposal review | professor | Approval with a supervisor chosen | UC-12 |
| `client/screenshots/e2e/08-professor-proposal-approved.png` | Proposal review | professor | After approval | UC-12 |
| `client/screenshots/e2e/09-admin-project-supervisor-card.png` | Project detail | admin | Supervisor card on the project page | UC-09 |
| `client/screenshots/e2e/10-admin-supervisor-reassigned.png` | Project detail | admin | Supervisor reassigned, shown in the history | UC-09 |
| `client/screenshots/e2e/11-student-intermediate-submitted.png` | Submit deliverable | student | Intermediate deliverable submitted | UC-14 |
| `client/screenshots/e2e/12-supervisor-review-comment.png` | Deliverable review | supervisor | Comment on the deliverable | UC-16 |
| `client/screenshots/e2e/13-supervisor-acknowledged.png` | Deliverable review | supervisor | Deliverable acknowledged | UC-16 |
| `client/screenshots/e2e/14-student-final-submitted.png` | Submit deliverable | student | Final deliverable submitted | UC-15 |
| `client/screenshots/e2e/15-student-project-final-submitted.png` | Project detail | student | Project in FINAL_SUBMITTED | UC-15 |
| `client/screenshots/e2e/16-supervisor-defence-form.png` | Defence scheduling and jury | supervisor | Defence form | UC-17 |
| `client/screenshots/e2e/17-supervisor-defence-scheduled.png` | Defence scheduling and jury | supervisor | Defence scheduled with 3 jury members | UC-17 |
| `client/screenshots/e2e/18-jury-session-form.png` | Defence session record | jury member | Session form | UC-18 |
| `client/screenshots/e2e/19-jury-session-closed.png` | Defence session record | jury member | Session closed | UC-18 |
| `client/screenshots/e2e/20-grading-rui-filled.png` | Jury grading sheet | jury member (rui) | Sheet filled in, not submitted | UC-19 |
| `client/screenshots/e2e/21-grading-rui-submitted.png` | Jury grading sheet | jury member (rui) | Sheet submitted | UC-19 |
| `client/screenshots/e2e/22-grading-sofia-filled.png` | Jury grading sheet | jury member (sofia) | Sheet filled in, not submitted | UC-19 |
| `client/screenshots/e2e/23-grading-sofia-submitted.png` | Jury grading sheet | jury member (sofia) | Sheet submitted | UC-19 |
| `client/screenshots/e2e/24-grading-marta-filled.png` | Jury grading sheet | jury member (marta) | Sheet filled in, not submitted | UC-19 |
| `client/screenshots/e2e/25-grading-marta-submitted.png` | Jury grading sheet | jury member (marta) | Sheet submitted | UC-19 |
| `client/screenshots/e2e/26-grading-complete-all-submitted.png` | Jury grading sheet | jury member | All three sheets submitted | UC-19 |
| `client/screenshots/e2e/27-admin-criteria-locked.png` | Edition administration | admin | Criteria read-only after grading (locked) | UC-07 |
| `client/screenshots/e2e/28-minutes-official.png` | Jury minutes preview | jury member | Official (non-draft) minutes | UC-20 |
| `client/screenshots/e2e/29-minutes-pdf-downloaded.png` | Jury minutes preview | jury member | After the minutes PDF download | UC-20 |
| `client/screenshots/e2e/30-project-closed.png` | Jury minutes preview | jury member | Project closed | UC-21 |
| `client/screenshots/e2e/31-student-project-closed-with-final-grade.png` | Project detail | student | Student sees the final grade | UC-24 |
| `client/screenshots/e2e/32-professor-edition-comparison.png` | Edition comparison | professor | Edition comparison | UC-23 |
| `client/screenshots/e2e/33-admin-professor-created.png` | Professors | admin | Professor created | UC-08 |
| `client/screenshots/e2e/34-admin-professor-made-admin.png` | Professors | admin | Admin right granted | UC-08 |
| `client/screenshots/e2e/35-admin-edition-year-changed.png` | Edition administration | admin | Academic year of a throw-away edition changed | UC-03 |
| `client/screenshots/e2e/36-admin-edition-delete-confirmation.png` | Edition administration | admin | Delete confirmation | UC-03 |
| `client/screenshots/e2e/37-admin-edition-not-empty.png` | Edition administration | admin | Plain-words refusal (EDITION_NOT_EMPTY) | UC-03 |
| `client/screenshots/e2e/38-admin-login-activity.png` | Login activity | admin | Failed and successful attempts listed | UC-10 |
| `client/screenshots/e2e/desktop-01-login.png` | Login (Electron app) | anonymous | Login screen in the real desktop app, origin app://juryflow | UC-01 |
| `client/screenshots/e2e/desktop-02-dashboard.png` | Dashboard (Electron app) | admin | Dashboard after sign-in in the desktop app | UC-01 |
| `client/screenshots/e2e/desktop-03-students.png` | Students administration (Electron app) | admin | Students screen loaded in the desktop app | UC-04 |

Other screenshot folders (not catalogued): `client/screenshots/` top level (19 files, high-fidelity mock-era shots), `client/screenshots/api-smoke/` (14 files from the admin smoke test).
