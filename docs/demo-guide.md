# Demo guide

A path of about ten minutes through JuryFlow with the demo data: a student group, a supervisor, a jury of three, grading, the minutes PDF and the administrator's screens. Button and heading names below are the ones on the screens (`scripts/fx-e2e.sh` drives the same steps through the client's service layer).

## Before the demo

1. Start Docker Desktop, then from the repository root:

   ```bash
   ./scripts/demo-up.sh
   ```

   It builds and starts PostgreSQL and the server with the demo profile, waits until `GET /api/health` answers and the demo data is seeded, and prints the demo accounts and their password. The password is generated on the first start and kept in `.demo/env` (gitignored); to choose your own, run `DEMO_PASSWORD='a-long-password' ./scripts/demo-up.sh` on the first start.
2. Start the JavaFX client in remote mode against that server (it connects to `http://localhost:8080` by default):
   - installed Windows app (`JuryFlow` in the Start menu): set `mode=remote` and `server.url=http://localhost:8080` in `juryflow.properties` (the installed copy is in `%LOCALAPPDATA%\JuryFlow`; or point `JURYFLOW_CONFIG` at your own copy). With the shipped `mode=local` the app starts its own server and needs PostgreSQL instead of Docker; or
   - from the repository: `cd client-fx && ./mvnw javafx:run`.
3. Check the top bar of any screen: **Server connected**.

Start one client window per role (run the app twice), so that you can switch person without signing out. Every demo account has the same password, shown by `demo-up.sh`.

## The demo data

One course ("Project course") with two editions, three milestones each (Milestone 1 and 2 intermediate, Final submission) and four criteria (Report quality 30, Technical solution 30, Presentation 20, Answers to questions 20: 100 in total; grades are on a 0 to 20 scale). Professors: `marta` (also administrator), `carlos`, `rui`, `sofia`. Every account has the same password.

### Edition 2026/2027 (current): a project in every workflow state

| Project | State | Students (first = author) | Supervisor | Jury | Who sees what |
| --- | --- | --- | --- | --- | --- |
| Library seat booking app | Proposed | `bruno`, `eva` | none yet | none | `marta` and the other professors: waiting for a decision (the path below approves it) |
| Student wellbeing check-in | Under evaluation | `filipe`, `gina` | none yet | none | professors: evaluation started, decision open |
| Peer tutoring marketplace | Changes requested | `iris`, `joao` | none | none | `iris`, `joao` see the request and can resubmit |
| Smart campus occupancy monitor | In progress | `ana`, `carla`, `diogo` | `carlos` | none | `carlos`: Milestone 1 awaiting review (already commented); the student path starts here |
| Accessible route planner for the campus | Final submitted | `katia`, `luis` | `rui` | none | `rui`: the final report is waiting, the defence can be scheduled |
| Energy dashboard for student residences | Defence scheduled (in ten days) | `marco`, `nuno`, `olga` | `sofia` | `carlos`, `rui`, `marta` | the jury sees it under "My juries"; the session is not recorded yet |
| Lost and found platform | Defended (grading open) | `paulo`, `rita` | `carlos` | `marta`, `rui`, `sofia` | the three jury members can grade now; nobody has submitted a sheet |
| Campus bike sharing analytics | Closed | `sara`, `tiago`, `ursula` | `rui` | `carlos`, `marta`, `sofia` | minutes are official; grades 16.10, 15.40 and 14.80 (students see only their own) |

`hugo` is enrolled without a group (to submit a new proposal). Because a sheet has been submitted in this edition, its criteria are locked (the **Editions** screen says so). That is consistent: the criteria are complete and unchanged, and the "Lost and found platform" can still be graded with them.

### Edition 2025/2026 (finished): history for the comparison

Twenty other students (`andre`, `beatriz`, `claudio`, `daniela`, `emanuel`, `fabio`, `graca`, `henrique`, `ines`, `jorge`, `laura`, `miguel`, `nadia`, `oscar`, `patricia`, `ricardo`, `simao`, `telma`, `vasco`, `xavier`) and nine projects, all dated in the 2025/2026 academic year (proposals in October and November 2025, defences in June 2026):

| Project | Outcome | Approved after | Supervisor | Final grades |
| --- | --- | --- | --- | --- |
| Smart parking guidance | Closed | 3 days | `carlos` | 15.30, 15.70, 15.00 |
| Hospital queue predictor | Rejected | | | |
| Recycling bin telemetry | Closed | 7 days | `rui` | 12.60, 13.00, 12.30 |
| Open-data air quality map | Closed | 2 days | `sofia` | 17.40, 17.80 |
| Exam scheduling optimiser | Closed | 12 days | `marta` | 8.90, 9.30, 8.60 |
| Gamified onboarding app | Rejected | | | |
| Greenhouse monitoring kit | Closed | 5 days | `carlos` | 11.20, 11.60 |
| Podcast transcription tool | Closed | 9 days | `rui` | 14.10, 14.50 |
| Crowd-sourced campus map | In progress (never finished) | 6 days | `marta` | |

The **Edition comparison** (professor menu) then shows 2025/2026 with an approval rate of 78 %, about 4.9 days to approval, an average grade of 13.15 and grades in all four buckets (3, 5, 5 and 2 students), next to 2026/2027 with its projects in eight different states.

## The path

### 1. A student's view (ana, 1 min)

Sign in as `ana`. The **Student dashboard** shows the project (theme, status **In progress**, supervisor Carlos Mendes, group, next deadline), the milestone table (Milestone 1 is **Commented**) and the recent activity. Open **Project** in the menu: the project detail with its full history (approved, supervisor assigned, submitted, commented). Point out that every action is a history row.

### 2. The supervisor reviews (carlos, 1 min)

In a second window sign in as `carlos`. On the **Professor dashboard**, "Supervised projects" lists the project with **Review Milestone 1**. Open it: **Deliverable review** shows `milestone-1.pdf` and the comment already sent. Click **Acknowledge** (the message "Deliverable acknowledged." appears; an acknowledged deliverable can no longer be replaced).

### 3. The proposals (marta, 2 min)

Sign in as `marta` (administrator). The dashboard lists the pending proposals. Open **Review** on "Library seat booking app": **Proposal review** with the proposal, its history and the decision (Approve, Reject, Request changes). Click **Start evaluation**, choose **Approve**, pick a supervisor, write a comment and click **Submit decision** ("Decision saved."). Mention that rejecting or requesting changes is the same form.

### 4. The final submission and the defence (ana, carlos, 2 min)

- As `ana`: **Submit deliverable**, Milestone "Final submission", attach any PDF (a file of a few kilobytes is enough), **Submit deliverable**. The project page now says the project is **Final submitted** and that the final grade is "available after the project is closed".
- As `carlos`: on the dashboard click **Schedule the defence**. In **Defence scheduling and jury** enter a date (after the deadlines, for example 2027-06-15), a start time (10:00), the room (Room C1), the planned duration (45) and the three jury members (**Jury member 1 to 3**: Rui Alves, Sofia Lima, Marta Costa). **Save schedule and jury** ("Defence scheduled."). A professor cannot sit on two overlapping defences (the server refuses with a clear message).

### 5. The defence session (rui, 1 min)

As `rui`: **Open session** in "My juries". **Defence session record**: tick the attendance, fill in the time used and the notes, **Save record**, then **Close session** ("Session closed."). The project becomes Defended.

### 6. Grading (rui, sofia, marta, 2 min)

Each of the three jury members opens **Grade** on the dashboard (the **Jury grading sheet**), enters a score per student and per criterion (0 to 20) and clicks **Submit my scores**. A sheet is locked once submitted. When the third member submits, the message says all jury members submitted and the project is **Graded**. Grades are individual: give the two students different scores to show it. The edition's criteria are now locked (see the **Editions** screen, "The criteria are locked").

### 7. Minutes and closing (marta, 1 min)

As `marta`: **Minutes** shows the official minutes (attendance, time used, per-criterion averages, final grades, signature lines). **Download minutes PDF** opens the native Save As dialog. Then **Close project** ("The project is closed."). As `ana`, open **Project**: the project is **Closed** and shows the student's own final grade out of 20 (nothing about the other students).

### 8. Administration (marta, remaining time)

Show, in the **Administration** menu:

- **Editions**: edit the year, delete (with a confirmation; an edition with students or projects cannot be deleted), milestones and criteria.
- **Students**: search, register a student (the new student must change the initial password at the first sign-in), enrol, import from a spreadsheet (dry run first).
- **Professors**: create a professor, make or remove administrator rights (not your own).
- **Login activity**: every sign-in, successful or failed, with the address.
- **Edition comparison** (professor menu): projects by state, approval rate, average grade, grade distribution per edition.
- On a project page, an administrator can **Reassign supervisor** until the defence is scheduled.

## Reset the demo data

```bash
./scripts/demo-down.sh --reset     # stops the containers, deletes the database volume and .demo/
./scripts/demo-up.sh               # seeds both editions again, with a new generated password
```

`./scripts/demo-down.sh` without `--reset` only stops the containers: the data (including what you did in the demo) is kept and `./scripts/demo-up.sh` continues from it. Run the reset before every presentation if you want the starting point of this guide, because the path above moves the "Smart campus occupancy monitor" project to Closed (and uses the date 2027-06-15, which is free for every jury).

If `demo-up.sh` complains that the demo data exists with another password, a database from an earlier start is still there: use `--reset`.

## If something does not work

- **Server unreachable** in the top bar: `docker compose --env-file .demo/env logs server`, and check that nothing else uses port 8080 (`SERVER_PORT=8081 ./scripts/demo-up.sh` on the first start changes it; the client then needs `server.url` in `juryflow.properties`, see the README).
- **Too many failed sign-ins**: after five failures for one username the server answers 429 for 15 minutes. Wait or reset.
- **Defence cannot be scheduled**: the date must be free for all three jury members; choose another slot.
