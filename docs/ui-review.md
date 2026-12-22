# UI review (client-fx)

A pass over every screen for each demo role in `docs/demo-guide.md`, done by walking the FXML views and their
controllers. Checked on each screen: confirmation before destructive steps, success feedback after saving,
inline validation, layout at the minimum window size (1024x700), keyboard use (Enter/Escape, focus order) and
the F1 help entry. Items marked "see fix/..." were handled on a parallel branch.

Legend: **ok** already fine, **fixed** changed on `fix/ui-audit`.

## Every role

- [fixed] Minimum window size is 1024x700 (was 1100x700): `JuryFlowApp.applyWindowLimits`. Shell screens sit in a
  vertical scroll pane (`ViewLoader`), so content scrolls instead of being cut off; tested at 1024x700.
- [ok] Errors show as a banner that stays until closed; successes fade after five seconds (`ScreenFrame`).
- [fixed] A success message can now follow the person to the next screen (`BaseController.showSuccessOnNextScreen`),
  for forms that close on success.
- [fixed] Validation messages are bold and sit just under their field (theme.css, feedback section).
- [ok] F1 help: every `Screen` has an entry in `help.json`. [fixed] Fuller steps for Professors, Login activity,
  Change password and Edition comparison.
- Sidebar footer and button hierarchy: see fix/ui-buttons.
- Back/forward, breadcrumbs, "Defence minutes" rename and its help entry: see fix/ui-navigation.
- Search fields with a clear button: see fix/ui-lists.
- Table empty/loading/error states and date formats: see fix/ui-tables.

## Sign in and account (everyone)

- [ok] Sign in: Enter signs in (default button), empty fields and lockout are explained.
- [ok] Change password: inline errors per field, Enter saves, success message.

## Student (ana, hugo, sara)

- Dashboard, Project: [ok] read-only; history and grade note are clear.
- Proposal (hugo):
  - [ok] Inline errors for edition, theme, summary and members.
  - [fixed] Submit/Resubmit is the default button (Enter in the theme field submits; the summary keeps Enter for new lines).
  - [fixed] Cancel asks "Discard your changes?" when something was typed; an untouched form leaves at once.
  - [fixed] After submitting, the project screen shows "Proposal submitted..." (before, the form closed silently).
- Submit deliverable (ana): [ok] inline file/notes errors, success "Version N of ... was submitted.".
- Closed project with grade (sara): [ok] grade shown only to the student it belongs to.

## Professor (marta, carlos, rui, sofia)

- Proposal review (marta): [ok] Reject and Request changes are confirmed; inline comment/supervisor errors; success message.
- Deliverable review (carlos):
  - [ok] Acknowledge is confirmed and reported.
  - [fixed] "Send comment" is disabled until something is written (no empty submit).
- Scheduling and jury (rui):
  - [ok] Inline errors for date, time, duration, room and jury; success message.
  - [fixed] Enter saves the schedule (default button), Escape closes the form (cancel button).
- Session record (sofia): [ok] Closing the session is confirmed; save and close are reported.
- Grading sheet (jury): [ok] Submitting the sheet is confirmed; save and submit are reported.
- Minutes (supervisor): [ok] Closing the project is confirmed and reported; saving the PDF is reported.
- Project (staff view): [ok] Changing the supervisor is confirmed and reported.
- Edition comparison: [ok] read-only.

## Administrator (marta)

- Editions: [ok] deleting an edition or a milestone is confirmed; every save is reported; inline errors for course,
  year, milestone and criteria (weights must add up to 100).
- Students: [ok] removing a student from an edition and importing a CSV are confirmed; register/import/copy reported.
- Professors: [ok] granting or revoking admin rights and deactivating are confirmed; your own row cannot be changed;
  "last administrator" is explained.
- Login activity: [ok] read-only.

## Tests

`client-fx/src/test/java/pt/ua/juryflow/client/workflow/UiFeedbackTest.java`: window minimum size and no horizontal
overflow at 1024x700, default button on the proposal form, success message after submitting a proposal,
confirmation before discarding a typed proposal, no confirmation when nothing was typed. Existing tests already cover
the other confirmations (e.g. `ProfessorsAdminScreenTest`) and validation messages (`StudentWorkflowTest`).
