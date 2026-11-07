import { routes } from "@/data/app-shell/routes";
import type { NavGroup } from "@/types/app-shell/app-shell-types";

export const shellContent = {
  appName: "JuryFlow",
  mockNotice: "Mock data - resets on reload",
  connection: { checking: "Checking server", up: "Server connected", down: "Server unreachable - retrying" },
  account: "Change password",
  noEdition: "No edition yet",
  signOut: "Sign out",
  devScreens: "All screens",
  loginRedirect: "Redirecting to sign in...",
  roleLabels: { student: "Student", professor: "Professor", admin: "Professor admin" },
  denied: {
    title: "You cannot open this page",
    body: "Your account does not have access to this area.",
    action: "Go to my dashboard",
  },
};

export const studentNav: NavGroup[] = [
  {
    title: "My project",
    items: [
      { label: "Dashboard", href: routes.studentDashboard },
      { label: "Proposal", href: routes.proposalForm },
      { label: "Project", href: routes.projectDetail },
      { label: "Submit deliverable", href: routes.deliverableSubmission },
    ],
  },
];

export const professorNav: NavGroup[] = [
  {
    title: "Projects",
    items: [
      { label: "Dashboard", href: routes.professorDashboard },
      { label: "Proposal review", href: routes.proposalReview },
      { label: "Deliverable review", href: routes.deliverableReview },
      { label: "Edition comparison", href: routes.editionComparison },
    ],
  },
  {
    title: "Defences",
    items: [
      { label: "Scheduling and jury", href: routes.defenceScheduling },
      { label: "Session record", href: routes.defenceSession },
      { label: "Grading sheet", href: routes.gradingSheet },
      { label: "Minutes", href: routes.minutesPreview },
    ],
  },
];

export const adminNav: NavGroup = {
  title: "Administration",
  items: [
    { label: "Editions", href: routes.editionAdmin },
    { label: "Students", href: routes.studentsAdmin },
    { label: "Professors", href: routes.professorsAdmin },
    { label: "Login activity", href: routes.loginActivity },
  ],
};
