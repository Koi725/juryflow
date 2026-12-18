# User guide

How to use JuryFlow as a student, as a professor (supervisor or jury member) and as an administrator. Button and heading names are the ones on the screens. Terms are explained in the [glossary](glossary.md); the exact rules and error codes are in [domain.md](domain.md) and [api.md](api.md). The screenshots are the ones kept in `client-fx/screenshots/` (TODO: the image links below still point to the old web client's `client/screenshots/` and are replaced when `scripts/fx-capture.sh` has produced the JavaFX screenshots).

## Contents

1. [What JuryFlow does](#1-what-juryflow-does)
2. [Signing in, your password and your account](#2-signing-in-your-password-and-your-account)
3. [Student](#3-student)
4. [Professor, supervisor and jury member](#4-professor-supervisor-and-jury-member)
5. [Administrator](#5-administrator)
6. [Common messages and what they mean](#6-common-messages-and-what-they-mean)
7. [FAQ](#7-faq)

## 1. What JuryFlow does

JuryFlow follows a university group project from the first idea to the final grade. A group of students proposes a project, a professor approves it and becomes its supervisor, the group submits files at each milestone, a jury of three professors hears the defence and grades every student, and the system produces the minutes as a PDF. Every action is kept in a history that nobody can edit.

There are two kinds of account, **student** and **professor**. An **administrator** is a professor with an extra flag. *Supervisor* and *jury member* are not accounts: they are tasks a professor is given on a project. There is no sign-up screen; accounts are created by an administrator (see [FAQ](#why-is-there-no-sign-up)).

### The lifecycle in plain words

| Step | What happens | Who acts | State afterwards |
| --- | --- | --- | --- |
| 1. Proposal | A student sends a theme, a summary and a group of 2 to 5 students | Student | Proposed |
| 2. Evaluation | A professor opens the proposal | Professor | Under evaluation |
| 3. Decision | The professor approves it and picks a supervisor, rejects it, or asks for changes. A rejection or a request for changes needs a comment | Professor | Supervisor assigned, Rejected, or Changes requested |
| 3b. Changes | After a request for changes, the group edits and resubmits, which sends it back to step 2 | Student | Proposed |
| 4. Work | The group submits a file for each milestone; the supervisor comments and acknowledges | Student, supervisor | In progress |
| 5. Final submission | The group submits the file of the final milestone before its deadline | Student | Final submitted |
| 6. Scheduling | The supervisor (or an administrator) sets date, room and the three jury members | Supervisor, administrator | Defence scheduled |
| 7. Defence | After the defence a jury member records attendance, time used and behaviour notes, then closes the session | Jury | Defended |
| 8. Grading | Each of the three jury members scores every student on every criterion and submits. The third submission completes the grades | Jury | Graded |
| 9. Minutes and closing | The minutes are checked and downloaded as PDF; a jury member or an administrator closes the project | Jury, administrator | Closed |
| 10. Final grade | Each student reads their own final grade on their project page | Student | Closed |

A project that is **Rejected** or **Closed** is finished. A rejected group is freed and can send a new proposal.

## 2. Signing in, your password and your account

![Sign-in screen](../client/screenshots/final/01-login.png)

1. Open JuryFlow (the Windows app, or the address your administrator gave you).
2. Check that the top bar says **Server connected**. If it says "Server unreachable - retrying", nothing can be saved until the connection is back.
3. Enter your **Username** and **Password** and click **Sign in**. The usernames are case-sensitive.

**First sign-in.** If an administrator created your account, you first see "Choose a new password". Enter the current (initial) password, a new one of 8 to 72 characters that differs from it, repeat it, and save. Until you do, no other screen works.

![Forced password change](../client/screenshots/final/02-forced-password-change.png)

**Changing your password later.** Open **Change password** in the top bar, enter the current password and the new one twice. Your other sessions are signed out; the current one stays open.

![My account](../client/screenshots/final/06-account.png)

**Rules that apply to everyone**

- After 5 failed attempts for one username within 15 minutes, further attempts are refused, even with the right password, until the wait is over. The message tells you how long to wait. A shared network address has a higher limit (20).
- A deactivated account cannot sign in.
- A sign-in lasts a limited time (8 hours unless the server was configured otherwise); after that you are asked to sign in again.
- Dates and times (deadlines, the defence time) are entered and shown in UTC.

## 3. Student

Menu "My project": **Dashboard**, **Proposal**, **Project**, **Submit deliverable**.

### What you can do

- send a proposal with your group, and edit and resubmit it if changes are requested;
- follow your project: status, supervisor, group, deadlines, comments and the action history;
- submit and replace deliverables (PDF or ZIP);
- read your own final grade once the project is closed.

You cannot see other groups, other students' grades or the grading sheets.

### Dashboard

![Student dashboard](../client/screenshots/final/03-student-dashboard.png)

Shows your project (theme, status, supervisor, group, next deadline), the table "Milestones and deadlines" with a **Submit** or **View** button per row, and "Recent activity". Without a project it offers **Submit a proposal**.

### Task: send a proposal

1. Click **Proposal** (or **Submit a proposal**).
2. Write the **Theme** (5 to 120 characters) and the **Summary** (30 to 1500 characters: goals, scope and expected result).
3. Under "Group members", pick students in **Add a student** and click **Add member**. You are already in the group. The list only offers students who are enrolled in your edition, active, and not already in a project.
4. Click **Submit proposal**.

![Proposal form](../client/screenshots/final/07-proposal-form.png)

Rules: the group has 2 to 5 different students; a student can be in only one project per edition. If you already have a project, the form says "You already have a project" and offers **Open my project**.

### Task: follow the decision

The status on your dashboard and on **Project** moves from *Proposed* to *Under evaluation* and then to one of:

- **Supervisor assigned**: approved. The supervisor is shown on your project and you can submit deliverables.
- **Changes requested**: the evaluator's comment is shown on the form. Click **Edit and resubmit**, change the theme, the summary or the group, and click **Resubmit proposal**. It goes back to *Proposed*.
- **Rejected**: the comment explains why. The group is freed and you can send a new proposal.

![Project detail](../client/screenshots/final/04-project-detail.png)

### Task: submit a deliverable

1. Click **Submit deliverable** (or **Submit** on the dashboard).
2. Pick the **Milestone**. The card shows its type, deadline and time left.
3. Choose the **File**: a `.pdf` or `.zip` of up to 25 MB. The file must really be a PDF or a ZIP, not just renamed.
4. Optionally add **Notes for the supervisor** (up to 500 characters).
5. Click **Submit deliverable**.

![Deliverable submission](../client/screenshots/final/05-deliverable-submission.png)

To replace a file, choose the milestone again and click **Replace submission**. Every upload is a new version (`v1`, `v2`, ...); the supervisor's comments on earlier versions stay visible.

**Rules**

- Deliverables are accepted only after a supervisor was assigned and until the final deliverable is in (states *Supervisor assigned* and *In progress*).
- An **intermediate** milestone can be submitted after its deadline; it is marked **late**.
- The **final** milestone is refused after its deadline.
- Once the supervisor **acknowledges** a deliverable, it can no longer be replaced.
- After the final deliverable is submitted the project is *Final submitted* and no more files are accepted.
- Submitting the first deliverable moves the project from *Supervisor assigned* to *In progress*; submitting the final one moves it to *Final submitted*.

### Task: read your final grade

When the project is **Closed**, **Project** shows the card "Your final grade" with your own grade out of 20 and the closing date. Before that it says the grade is available after the project is closed. The grade is yours alone: nothing about the other students or about each jury member's scores is shown. Grades are individual, so members of one group can have different grades.

![Closed project with the final grade](../client/screenshots/e2e/31-student-project-closed-with-final-grade.png)

## 4. Professor, supervisor and jury member

Menu "Projects": **Dashboard**, **Proposal review**, **Deliverable review**, **Edition comparison**. Menu "Defences": **Scheduling and jury**, **Session record**, **Grading sheet**, **Minutes**.

### What you can do

Any professor can evaluate proposals and decide on them, read any project, and open the edition comparison. What else you can do depends on the project:

| You are... | You can |
| --- | --- |
| the **supervisor** of a project | comment on and acknowledge its deliverables; schedule its defence; read its session, grading and minutes |
| a **jury member** of a defence | record and close the session; enter and submit your grading sheet; read the minutes; close the project once graded |
| an **administrator** | everything an administrator can do (see chapter 5), including scheduling any defence and closing any project |

### Dashboard

![Professor dashboard](../client/screenshots/final/08-professor-dashboard.png)

- **Pending proposals**: proposals waiting for evaluation, with **Review**.
- **Supervised projects**: your projects, with the next thing waiting for you ("Review Milestone 1" or "Schedule the defence").
- **My juries**: defences where you are a jury member, with **Open session**, **Grade** and **Minutes**.
- **Projects in progress (administrator)**: only for administrators.

### Task: evaluate a proposal

1. On the dashboard click **Review**, or open **Proposal review** and choose the proposal.
2. Read the theme, group, summary and history.
3. Click **Start evaluation**. The group sees that it is under evaluation.
4. Under "Decision" choose one and click **Submit decision**:
   - **Approve**: pick the **Supervisor** (any active professor). The project gets its supervisor and can start.
   - **Reject**: the proposal is closed and the students are freed. A comment is required.
   - **Request changes**: the group edits and resubmits. A comment is required.

![Proposal review](../client/screenshots/final/09-proposal-review.png)

Rules: the comment is 5 to 1000 characters and visible to the group; a decision is possible only while the proposal is *Under evaluation* (otherwise the screen says "No decision can be taken now").

### Task: review a deliverable (supervisor)

1. Open **Deliverable review**; the list "Submission awaiting review" has the current versions that you have not acknowledged yet.
2. Read the students' notes, and click **Download file** to open the file.
3. Write a **Comment** (3 to 1000 characters) and click **Send comment**, and/or click **Acknowledge**.

![Deliverable review](../client/screenshots/final/10-deliverable-review.png)

Rules: only the supervisor of the project can comment and acknowledge. An acknowledged deliverable is read-only and can no longer be replaced by the students. If the students upload a new version while you read, the old one is "superseded" and you must reload to see the current one.

### Task: schedule the defence (supervisor or administrator)

1. After the final submission, click **Schedule the defence** on the dashboard, or open **Scheduling and jury**.
2. Choose the project and fill in **Date**, **Start time** (UTC), **Room** (or an online link, 2 to 60 characters) and **Planned duration** (15 to 180 minutes).
3. Choose **Jury member 1, 2 and 3**: three different professors. The supervisor may be one of them.
4. Click **Save schedule and jury**.

![Defence scheduling](../client/screenshots/final/11-defence-scheduling.png)

Rules: the defence must be in the future; the project must be *Final submitted* (or *Defence scheduled*, to reschedule); a professor cannot be on two defences that overlap in time (back to back is allowed); rescheduling is possible until the session is closed. The "Schedule overview" table lists all defences.

### Task: record the defence session (jury member)

1. On the dashboard click **Open session** under "My juries".
2. Tick **Present** for each participant (students, jury members, supervisor).
3. Enter the minutes used by each party next to the planned minutes.
4. Write a note on each student's behaviour (optional, up to 1000 characters).
5. Click **Save record** as often as you need. When the defence is over, click **Close session**.

![Defence session record](../client/screenshots/final/13-defence-session.png)

Rules: closing needs at least one student and one jury member marked present; a closed record cannot be changed; closing moves the project to *Defended*.

### Task: grade the students (jury member)

1. Click **Grade** on the dashboard (or open **Grading sheet**). The sheet shows your scores for every student and criterion, with the weights.
2. Enter a score for each cell. The score must be inside the criterion's scale. **Save draft** keeps your work without locking it.
3. When every cell is filled, click **Submit my scores**. Your sheet is locked.

![Grading sheet](../client/screenshots/final/14-grading-sheet.png)

You see your own sheet and the sheets of members who already submitted; the final grade shown is provisional until all three have submitted. When the third member submits, the project becomes *Graded* and the final grades are stored for good.

Rules: only the three jury members grade; grading opens when the session is closed (*Defended*); it needs the edition's criteria to add up to 100; the supervisor and administrators can read submitted sheets but not edit; submitting twice is refused. The first submitted sheet **locks the criteria** of the edition.

### Task: minutes and closing

1. Open **Minutes** (also from the dashboard). They are available once the session is closed. Until the project is *Graded* they carry a *Draft* note and the grades are provisional.
2. Check them, then click **Download minutes PDF** (the app opens a Save As dialog) or **Print / save as PDF**. The PDF is A4, with the title at the top and the signature lines at the bottom of the last page.
3. When the project is *Graded*, a jury member or an administrator clicks **Close project**. The project becomes *Closed* and the students can read their grade.

![Minutes](../client/screenshots/final/15-minutes.png)

![Minutes PDF downloaded](../client/screenshots/e2e/29-minutes-pdf-downloaded.png)

### Edition comparison

**Edition comparison** puts the editions of a course side by side: students, projects, approval rate, average days to approval, average final grade, the grade distribution and the projects by state. Any professor can open it.

![Edition comparison](../client/screenshots/final/12-edition-comparison-professor.png)

## 5. Administrator

An administrator is a professor with the admin flag. In addition to chapter 4 the menu has "Administration": **Editions**, **Students**, **Professors**, **Login activity**.

### What you can do

- create courses and editions, and set up milestones and criteria;
- register and enrol students, import a spreadsheet, deactivate and reactivate accounts;
- create professors and make or remove administrators;
- reassign the supervisor of a project;
- read the login activity;
- schedule any defence and close any project.

### Task: set up an edition

![Editions](../client/screenshots/final/16-edition-admin.png)

1. **Editions** > "New course": enter a **Code** and a **Name**, click **Create course**. The code is unique, ignoring case.
2. "New edition": pick the course, enter the **Academic year** as two consecutive years (for example `2027/2028`), click **Create edition**. A course cannot have two editions for the same year.
3. Click **Manage** on the edition.
4. Milestones: **Add milestone** with a name (unique in the edition), an optional description (up to 2000 characters), a deadline (UTC) and the type, *Intermediate* or *Final*. There can be only one *Final* milestone.
5. Criteria: add one row per criterion with a name, a **Weight (%)** and the scale (**Minimum**, **Maximum**, with the minimum below the maximum). The **Total** must be exactly 100, then click **Save criteria**. The whole set is saved at once.

Other actions on an edition: **Edit year** (corrects the academic year; the course must not already have an edition for the new year) and **Delete** (asks for a confirmation).

![Delete confirmation](../client/screenshots/e2e/36-admin-edition-delete-confirmation.png)

Rules:

- Grading is refused for an edition whose weights do not add up to 100.
- An edition can be deleted only if it was never used: no enrolled students, no projects (a rejected proposal counts) and no submitted files. Otherwise the app says it cannot be deleted. Its unused milestones and criteria go with it.
- After the first jury sheet is submitted, the criteria are locked and the screen shows "The criteria are locked". Create a new edition to change them.

![Criteria locked](../client/screenshots/e2e/27-admin-criteria-locked.png)

### Task: register and enrol students

![Students](../client/screenshots/final/17-students-admin.png)

1. **Students** > "Edition for enrolment and import": choose the edition.
2. "Register a student": enter **Student number** (letters and digits, up to 32), **Full name**, **Email**, **Username** (3 to 64 characters: letters, digits, `.`, `_`, `-`) and an **Initial password** (8 to 72 characters). Click **Register student**. The student must change the password at the first sign-in.
3. To enrol: choose the student in **Enrol a student** and click **Enrol**. Enrolling again is harmless ("was already enrolled"). **Remove** only removes the enrolment, not the account.
4. To stop an account from signing in: **Deactivate**; **Reactivate** reverses it. Accounts are never deleted, and you cannot deactivate yourself.
5. Use **Search** (name, number, email or username) and the Status filter to find accounts.

### Task: import students from Excel

1. Prepare an `.xlsx` file (first sheet, header in the first row) with the columns `student_number`, `full_name`, `email`, `username`, up to 500 students and 2 MB. **Download a sample file** shows the layout.
2. Choose the edition and the **Spreadsheet**. The app first checks the file and shows a result per row: *New account*, *Already exists* or *Error*.
3. If no row has an error, click **Import students**. If any row has an error, nothing is imported: fix the file and upload it again. **Discard** drops the check.
4. After the import, "Initial passwords" lists the generated 12-character password of each new account. They are shown only once: use **Copy all** or **Download CSV** and give them to the students.

Rules: students that already exist (same student number) are not changed but are added to the edition; a student number or username that appears twice in the file is an error; imported students must change their password at the first sign-in.

### Task: create professors and administrators

![Professors](../client/screenshots/final/19-professors-admin.png)

1. **Professors** > "Create a professor": **Full name**, **Email**, **Username**, **Initial password**, and tick **Administrator** if needed. Click **Create professor**. The professor must change the password at the first sign-in.
2. In the list, **Make administrator** or **Remove administrator**.

Rules: you cannot remove your own administrator rights; the last active administrator cannot be removed. Professors cannot be imported from Excel.

### Task: reassign a supervisor

Open the project (from the dashboard card "Projects in progress (administrator)"). In the "Supervisor" card choose a professor in **New supervisor** and click **Reassign supervisor**. The change is recorded in the history and the new supervisor can review at once.

![Supervisor reassignment](../client/screenshots/final/21-project-detail-admin-supervisor.png)

Rules: possible only while a supervisor exists and the defence is not scheduled (states *Supervisor assigned*, *In progress* and *Final submitted*); the new supervisor must be an active professor other than the current one. If someone schedules the defence at the same moment, one of the two actions waits for the other, and a reassignment that comes second is refused.

### Task: read the login activity

![Login activity](../client/screenshots/final/20-login-activity.png)

**Login activity** lists sign-in attempts, newest first, with page navigation: when, username as typed, result (*Signed in* or *Failed* with the reason: unknown username, wrong password, account is inactive, blocked: too many attempts) and address. Passwords are never recorded. Entries older than the retention period (365 days by default) are removed automatically.

## 6. Common messages and what they mean

The app turns the server's error codes into these messages (they come from the client's `error-content` data). A code that is not in the first table shows the server's own text, explained in the second table.

### Messages with a fixed text

| Message | When it appears | What to do |
| --- | --- | --- |
| The server cannot be reached. Check the connection and the server address, then try again. | The app got no answer from the server | Check the network and the "Server connected" indicator; check the server address (`server-url`) or the local server settings in `juryflow.properties` |
| You are not allowed to do this. | Your account or your relation to the project does not allow the action (for example scheduling a defence of a project you do not supervise) | Ask the right person: the supervisor, a jury member or an administrator |
| You must choose a new password before you can continue. | Your account still has the password someone else set | Change the password on the screen shown at sign-in |
| The request could not be read. Reload the page and try again. | The server could not read what the page sent | Reload and repeat |
| Something in the request is missing or not valid. | A missing or bad value in the request | Reload and check the form |
| The project is not in a state that allows this step. Reload to see where it is now. | The step does not fit the project's current state, or someone else just changed it | Reload and check the status |
| One of the students already belongs to a project in this edition. | A group member is already in another project of the edition | Remove that student from the group |
| Deliverables can only be submitted once a supervisor is assigned and until the final one is in. | The project is before approval, or the final deliverable is already in | Wait for the approval; no more files are accepted after the final one |
| The deadline of the final submission has passed. | The final milestone's deadline is over | Contact the supervisor or an administrator |
| The supervisor already acknowledged this deliverable, so it cannot be changed. | You tried to replace an acknowledged file | The file is final; ask the supervisor |
| A newer version of this file was uploaded. Reload to see the current one. | You commented on or acknowledged a version that was replaced | Reload the review screen |
| A defence can only be scheduled once the final deliverable is submitted. | The project is not *Final submitted* (or *Defence scheduled*) | Wait for the final submission |
| A jury member has another defence at that time. Pick another time or another jury member. | One of the three professors has an overlapping defence | Change the time or the jury member |
| The defence session is already closed. | You tried to change a closed session (or the defence) | Nothing to do; a closed record is final |
| No defence is scheduled for this project yet. | Session or minutes asked before scheduling | Schedule the defence first |
| The defence did not take place yet. | Something that needs the defence to have happened | Close the session record first |
| Grades can only be entered after the defence session is closed. | The project is not *Defended* | A jury member must close the session record |
| The edition's grading criteria do not add up to 100. Ask an administrator to fix them. | The weights of the edition are not exactly 100 | An administrator corrects them in **Editions** |
| You already submitted your grades. They are locked. | You submitted your sheet before | Nothing to do |
| The minutes exist once the defence session took place. | Minutes asked before the defence | Close the session record first |
| A jury member already submitted grades in this edition, so its criteria can no longer be changed. | Criteria edited after the first submitted sheet | Create a new edition for different criteria |
| Your final grade is available after the project is closed. | A student asked for the grade before *Closed* | Wait until a jury member or an administrator closes the project |
| This edition has students enrolled or projects, so it cannot be deleted. Remove them first. | Deleting a used edition | Keep the edition; it can still be renamed (year) |
| The supervisor can only be changed before the defence is scheduled. | Reassignment too late (or a defence was scheduled at the same moment) | Not possible any more |
| The last active administrator cannot be removed. | Removing or deactivating the only administrator | Make another professor administrator first |
| The file is too large. | The upload is over the limit (25 MB for deliverables, 2 MB for the student import) | Make the file smaller |
| The server hit an unexpected problem. Try again; if it persists, tell an administrator. | An unexpected server error | Try again, then report it |
| Too many failed sign-in attempts. Try again in N seconds / N minutes. | Too many failed sign-ins for the username or the address | Wait the time shown, even if you now know the right password |

### Messages that show the server's text

| Message (or kind) | When it appears | What to do |
| --- | --- | --- |
| Invalid username or password | Sign-in failed (wrong password, unknown or deactivated account; the message does not say which) | Check the spelling (usernames are case-sensitive); an administrator can see the reason in *Login activity* |
| Field messages under an input, for example "Theme must have 5 to 120 characters", "A group has 2 to 5 students", "Choose a file to submit", "Only .pdf or .zip files are accepted", "The file is larger than 25 MB", "The defence must be in the future", "Room must have 2 to 60 characters", "Duration must be 15 to 180 minutes", "Choose 3 jury members", "A professor can sit only once on the jury", "At least one student must be present", "Use the format 2027/2028", "The second year must follow the first", "Username already taken", "Number already registered" | An input breaks a rule | Fix the field and send again |
| Password messages: "8 to 72 characters", "The new password must differ from the current one", "The passwords do not match", "Enter your current password" | Changing a password | Correct the field; a wrong current password is refused by the server |
| A "not found" message | The item does not exist or is not part of what you opened | Reload and go back to the dashboard |
| Duplicate messages (course code, milestone name, criterion name, username, student number, a second final milestone) | The value is already taken in that scope | Choose another value |
| "You cannot open this page" | Your account has no access to that area | Use "Go to my dashboard" |

## 7. FAQ

### Why is there no sign-up?
Accounts are created by an administrator: students are registered one by one or imported from Excel, professors are created on the **Professors** screen. This keeps the student list tied to the enrolments of each edition. The first administrator is created when the server is first set up. Ask an administrator for an account.

### I received a password from an administrator. Why am I asked to choose another one?
Every account created by someone else must change its initial password at the first sign-in. Until you do, no other screen works.

### I forgot my password. What now?
The app has no password-reset screen, and none is described in [api.md](api.md). Ask an administrator. Changing a password you know is done under **Change password**.

### Why does it say "Too many failed sign-in attempts"?
After 5 failed attempts for one username in 15 minutes (or 20 from one network address) the server refuses further attempts, even with the right password. Wait for the time shown in the message.

### Why can't I edit the criteria?
Either the weights do not add up to 100 yet (you can add or change a criterion as long as the total does not exceed 100, and grading needs exactly 100), or the criteria are **locked**: as soon as one jury member of any project in the edition has submitted a grading sheet, criteria can no longer be created, changed or deleted, so the minutes and final grades always match the criteria that were used. Saved but unsubmitted scores do not lock. For different criteria, create a new edition. Only administrators see the criteria editor at all.

### Why can't I submit the final report?
Check these, in this order:

1. **The project has no supervisor yet.** Deliverables open when the proposal is approved and a supervisor is assigned.
2. **The deadline of the final milestone has passed.** The final submission is refused after its deadline (intermediate ones are accepted and marked late).
3. **The final deliverable is already in.** After it, the project is *Final submitted* and takes no more files.
4. **The supervisor acknowledged it.** An acknowledged file is read-only.
5. **The file is not accepted.** Only a real `.pdf` or `.zip` up to 25 MB.
6. **You are not in the group**, or the project is *Rejected* or *Changes requested*.

### Why can't I edit my proposal?
A proposal can be edited only when changes were requested. Then **Edit and resubmit** is available to any group member. After a rejection, send a new proposal instead.

### Why can't I add a student to my group?
The list only offers students who are enrolled in your edition, active, and not in another project. A group has 2 to 5 students. If someone is missing, ask an administrator to enrol them.

### Why can't I send a new proposal?
A student belongs to one project per edition. Open your project from **Project**. A rejected proposal frees you, but a project in any other state keeps you in it.

### Why can't I replace my deliverable?
Either the supervisor already acknowledged it, or the project is not open for submissions (see "final report" above).

### Why don't I see my final grade?
The grade is shown only when the project is **Closed**: after all three jury members submitted their sheets and a jury member or an administrator closed the project. Until then the page says it is available after closing.

### Why is my grade different from my teammate's?
Grades are individual. The jury scores each student on every criterion, so two students of one group can get different grades. The final grade is the mean of the three jury members' weighted averages, on a 0 to 20 scale.

### Why can't I see the other jury members' scores?
You see your own sheet, and the sheets of members who already submitted. The others appear after they submit.

### Why can't I schedule the defence?
Only the supervisor of the project or an administrator can. The project must be *Final submitted*, the date must be in the future, you must pick three different active professors, and none of them may have an overlapping defence. The supervisor may be on the jury.

### Why can't I close the session record?
At least one student and one jury member must be marked present. And only jury members can close it. After closing, it cannot be changed.

### Why can't I grade?
Grading opens when the session is closed (*Defended*), only for the three jury members of that defence, and only when the edition's weights add up to 100. A submitted sheet is locked.

### Why are the minutes marked Draft?
Until every jury member has submitted, the project is not *Graded*, and the grades in the minutes are provisional. After that the minutes are official.

### Why can't I change the supervisor?
Only administrators can, and only until the defence is scheduled (states *Supervisor assigned*, *In progress*, *Final submitted*).

### Why can't I delete an edition?
An edition that has enrolled students, projects (a rejected proposal counts) or submitted files cannot be deleted. An unused edition can; the app asks for a confirmation. You can still correct its academic year.

![Edition not empty](../client/screenshots/e2e/37-admin-edition-not-empty.png)

### Why can't I remove my own administrator rights, or deactivate myself?
To avoid locking everyone out. The last active administrator can never be removed.

### Why does the time look different from my clock?
Deadlines and defence times are entered and shown in UTC.

### Where can I see what happened to a project?
In **Project**, "Action history": date, person, action and the change of state, for every action since the proposal.
