import { routes } from "@/data/app-shell/routes";
import type { GlossaryEntry, HelpScreen } from "@/types/help/help-types";

export const helpContent = {
  panel: "Help",
  openLabel: "Open the help panel",
  aboutHeading: "About this screen",
  whoHeading: "Who uses it",
  stepsHeading: "What to do here",
  glossaryHeading: "Glossary",
  shortcutsHeading: "Keyboard shortcuts",
  shortcuts: [
    ["Ctrl+K or Cmd+K", "Open the command palette"],
    ["F1", "Open this help panel"],
    ["Esc", "Close a panel, menu or dialog"],
  ] as [string, string][],
  restartTour: "Take the tour again",
  fallback: {
    title: "JuryFlow",
    purpose: "JuryFlow manages a course's group projects from the first proposal to the jury's grades and the signed minutes.",
    who: "Students, professors and administrators.",
    steps: ["Use the menu on the left to move between screens.", "Open the Help menu to restart the guided tour."],
  } satisfies HelpScreen,
};

export const helpScreens: Record<string, HelpScreen> = {
  [routes.studentDashboard]: {
    title: "Student dashboard",
    purpose: "Your project at a glance: its status, your supervisor, the next deadline and the latest activity.",
    who: "Students.",
    steps: ["Check the status and the next deadline.", "Open the project for the full history.", "Use Submit when a milestone is open."],
  },
  [routes.proposalForm]: {
    title: "Project proposal",
    purpose: "Describe the project and the group that will do it. A professor then evaluates it.",
    who: "Students without a project (or whose proposal needs changes).",
    steps: ["Write the theme and a summary.", "Add your group members (2 to 5 students, you included).", "Submit the proposal and follow its status on the project page."],
  },
  [routes.projectDetail]: {
    title: "Project detail",
    purpose: "The whole story of a project: where it is in the workflow, what happens next, its deliverables and its full history.",
    who: "Students of the group, the supervisor, the jury and administrators.",
    steps: ["Read the workflow and the What happens next card.", "Check each milestone in the deliverables table.", "Once the project is closed, students see their final grade here."],
  },
  [routes.deliverableSubmission]: {
    title: "Submit deliverable",
    purpose: "Upload the work for a milestone. The final submission belongs to the milestone of type Final.",
    who: "Students of the group.",
    steps: ["Choose the milestone.", "Attach the file and add a note.", "Submit; a new version replaces the old one until the supervisor acknowledges it."],
  },
  [routes.professorDashboard]: {
    title: "Professor dashboard",
    purpose: "Everything that waits for you: proposals to evaluate, supervised projects and your juries.",
    who: "Professors and administrators.",
    steps: ["Open a pending proposal to review it.", "Follow the link next to a supervised project to review or schedule.", "Open a session or grade from My juries."],
  },
  [routes.proposalReview]: {
    title: "Proposal review",
    purpose: "Evaluate a proposal and record the decision.",
    who: "Professors and administrators.",
    steps: ["Start the evaluation.", "Choose Approve (and a supervisor), Reject or Request changes.", "Write a comment for the group and submit the decision."],
  },
  [routes.deliverableReview]: {
    title: "Deliverable review",
    purpose: "Read what a group submitted, comment on it and acknowledge it.",
    who: "The supervisor of the project.",
    steps: ["Open the file.", "Send a comment if something must change.", "Acknowledge the deliverable when it is good; it can no longer be replaced."],
  },
  [routes.editionComparison]: {
    title: "Edition comparison",
    purpose: "Compare the editions of a course: students, projects by state, approval rate and grade distribution.",
    who: "Professors and administrators.",
    steps: ["Choose a course.", "Read the table, then the charts."],
  },
  [routes.defenceScheduling]: {
    title: "Defence scheduling and jury",
    purpose: "Set the date, the room and the jury of a project that submitted its final work.",
    who: "The supervisor of the project and administrators.",
    steps: ["Choose the project.", "Enter the date, time, room and duration.", "Pick three different professors for the jury and save."],
  },
  [routes.defenceSession]: {
    title: "Defence session record",
    purpose: "Record who attended the defence and how long each party spoke, then close the session.",
    who: "Jury members.",
    steps: ["Tick who was present.", "Fill in the time used and any note.", "Save the record, then close the session (it cannot be changed afterwards)."],
  },
  [routes.gradingSheet]: {
    title: "Jury grading sheet",
    purpose: "Score every student on every criterion. The final grade is the mean of the three jury members' grades.",
    who: "The three jury members.",
    steps: ["Enter a score for each student and criterion.", "Save as you go.", "Submit your scores; the sheet is then locked."],
  },
  [routes.minutesPreview]: {
    title: "Jury minutes",
    purpose: "The official minutes of the defence: attendance, time used, averages and final grades. A draft until grading is complete.",
    who: "The jury, the supervisor and administrators.",
    steps: ["Review the minutes.", "Download the PDF.", "Close the project once everything is signed off."],
  },
  [routes.editionAdmin]: {
    title: "Edition administration",
    purpose: "Courses, editions, milestones and grading criteria.",
    who: "Administrators.",
    steps: ["Create the course and the edition.", "Add milestones, with exactly one of type Final.", "Set the criteria so that the weights total 100, before grading starts."],
  },
  [routes.studentsAdmin]: {
    title: "Students administration",
    purpose: "Student accounts: register, enrol in an edition, import a spreadsheet, deactivate.",
    who: "Administrators.",
    steps: ["Pick the edition.", "Register a student or import a spreadsheet (check the dry run first).", "Enrol the students; they must change their initial password at the first sign-in."],
  },
  [routes.professorsAdmin]: {
    title: "Professors",
    purpose: "Professor accounts and administrator rights.",
    who: "Administrators.",
    steps: ["Create a professor with an initial password.", "Give or remove administrator rights (never your own)."],
  },
  [routes.loginActivity]: {
    title: "Login activity",
    purpose: "Every sign-in attempt, successful or failed, with its address and time.",
    who: "Administrators.",
    steps: ["Look for repeated failures.", "Page through older entries."],
  },
  [routes.account]: {
    title: "Change password",
    purpose: "Choose a new password for your account.",
    who: "Everyone.",
    steps: ["Enter your current password.", "Choose a new one (8 to 72 characters) and repeat it."],
  },
  [routes.projectDetailStaff]: {
    title: "Project detail",
    purpose: "The whole story of a project, with its deliverables and history. Administrators can also change the supervisor until the defence is scheduled.",
    who: "Supervisors, jury members and administrators.",
    steps: ["Read the workflow and what happens next.", "Check the deliverables and the history."],
  },
};

export const glossary: GlossaryEntry[] = [
  { term: "Edition", definition: "One run of a course in an academic year. Students, milestones, criteria and projects belong to one edition." },
  { term: "Milestone", definition: "A dated step of the course, intermediate or final, with a deadline for a deliverable." },
  { term: "Deliverable", definition: "The file a group submits for a milestone. Each submission is kept as a version." },
  { term: "Supervisor", definition: "The professor who guides a group, reviews its deliverables and schedules its defence." },
  { term: "Jury", definition: "Exactly three different professors who attend the defence and grade it." },
  { term: "Defence", definition: "The presentation of the final work in front of the jury, on a set date and room." },
  { term: "Criteria", definition: "What the jury scores, for example report quality. Each edition has its own list." },
  { term: "Weights", definition: "How much each criterion counts, in percent. Together they must total 100." },
  { term: "Minutes", definition: "The record of the defence: attendance, time used, averages and final grades, as a PDF." },
];
