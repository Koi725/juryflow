import { routes } from "@/data/app-shell/routes";
import type { DevScreenEntry } from "@/types/dev-screens/dev-screens-types";

export const devScreensContent = {
  title: "All screens",
  subtitle: "Development page: opens every screen as the right demo user (the ?demo= parameter only works in development builds).",
  columns: ["#", "Screen", "Audience", "Demo user", "Description"],
  backLabel: "Back to sign in",
  backHref: routes.login,
  statesTitle: "Workflow state badges",
  disabledTitle: "This page is only available in development builds",
  disabledBody: "Run the app with npm run dev, or build with NEXT_PUBLIC_DEV_PAGES=true.",
  screens: [
    { number: 1, slug: "login", title: "Login", audience: "Everyone", href: routes.login, demoUser: "", description: "Sign in with demo accounts" },
    { number: 2, slug: "student-dashboard", title: "Student dashboard", audience: "Student", href: routes.studentDashboard, demoUser: "ana", description: "Project summary, deadlines, activity" },
    { number: 3, slug: "proposal-form", title: "Proposal form", audience: "Student", href: routes.proposalForm, demoUser: "bruno", description: "Theme, summary and group members" },
    { number: 4, slug: "project-detail", title: "Project detail", audience: "Student", href: routes.projectDetail, demoUser: "ana", description: "Status timeline, deliverables, action history" },
    { number: 5, slug: "deliverable-submission", title: "Deliverable submission", audience: "Student", href: `${routes.deliverableSubmission}?milestone=2`, demoUser: "ana", description: "Upload a milestone deliverable" },
    { number: 6, slug: "professor-dashboard", title: "Professor dashboard", audience: "Professor", href: routes.professorDashboard, demoUser: "carlos", description: "Pending proposals, supervised projects, juries" },
    { number: 7, slug: "proposal-review", title: "Proposal review", audience: "Professor", href: `${routes.proposalReview}?id=3`, demoUser: "carlos", description: "Approve, reject or request changes" },
    { number: 8, slug: "deliverable-review", title: "Supervisor review", audience: "Supervisor", href: `${routes.deliverableReview}?submission=2`, demoUser: "carlos", description: "Acknowledge and comment on a deliverable" },
    { number: 9, slug: "edition-admin", title: "Edition admin", audience: "Admin", href: routes.editionAdmin, demoUser: "marta", description: "Editions, milestones, deadlines, criteria" },
    { number: 10, slug: "students-admin", title: "Students admin", audience: "Admin", href: routes.studentsAdmin, demoUser: "marta", description: "Student list, registration, Excel import preview" },
    { number: 11, slug: "defence-scheduling", title: "Defence scheduling", audience: "Professor", href: `${routes.defenceScheduling}?id=5`, demoUser: "carlos", description: "Schedule a defence and form the jury" },
    { number: 12, slug: "defence-session", title: "Defence session record", audience: "Jury", href: `${routes.defenceSession}?id=6`, demoUser: "carlos", description: "Participants, time per party, behaviour" },
    { number: 13, slug: "grading-sheet", title: "Jury grading sheet", audience: "Jury", href: `${routes.gradingSheet}?id=7`, demoUser: "carlos", description: "Scores per student, criterion and jury member" },
    { number: 14, slug: "minutes-preview", title: "Minutes preview", audience: "Jury", href: `${routes.minutesPreview}?id=7`, demoUser: "carlos", description: "Printable minutes with signature lines" },
    { number: 15, slug: "edition-comparison", title: "Edition comparison", audience: "Professor", href: routes.editionComparison, demoUser: "carlos", description: "Editions of a course side by side, with grade and state charts" },
    { number: 16, slug: "professors-admin", title: "Professors", audience: "Admin", href: routes.professorsAdmin, demoUser: "marta", description: "Create professors, grant or revoke administrator rights" },
    { number: 17, slug: "login-activity", title: "Login activity", audience: "Admin", href: routes.loginActivity, demoUser: "marta", description: "Paged table of sign-in attempts" },
  ] satisfies DevScreenEntry[],
};
