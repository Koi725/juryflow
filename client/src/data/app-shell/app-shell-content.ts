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
  collapse: "Collapse the sidebar",
  expand: "Expand the sidebar",
  breadcrumb: "Breadcrumb",
  skip: "Skip to the content",
  search: "Search or jump to...",
  searchLabel: "Open the command palette",
  help: "Help",
  helpMenu: { screen: "Help for this screen", tour: "Take the guided tour", palette: "Command palette" },
  connectionLost: "The server cannot be reached. JuryFlow keeps retrying.",
  connectionBack: "Connected to the server again.",
  userMenu: "Account",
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
      { label: "Dashboard", href: routes.studentDashboard, icon: "dashboard", tourId: "student-dashboard" },
      { label: "Proposal", href: routes.proposalForm, icon: "proposal", tourId: "student-proposal" },
      { label: "Project", href: routes.projectDetail, icon: "project", tourId: "student-project" },
      { label: "Submit deliverable", href: routes.deliverableSubmission, icon: "upload", tourId: "student-deliverable" },
    ],
  },
];

export const professorNav: NavGroup[] = [
  {
    title: "Projects",
    items: [
      { label: "Dashboard", href: routes.professorDashboard, icon: "dashboard", tourId: "professor-dashboard" },
      { label: "Proposal review", href: routes.proposalReview, icon: "proposal", tourId: "professor-proposals" },
      { label: "Deliverable review", href: routes.deliverableReview, icon: "review", tourId: "professor-deliverables" },
      { label: "Edition comparison", href: routes.editionComparison, icon: "comparison", tourId: "professor-comparison" },
    ],
  },
  {
    title: "Defences",
    items: [
      { label: "Scheduling and jury", href: routes.defenceScheduling, icon: "schedule", tourId: "professor-scheduling" },
      { label: "Session record", href: routes.defenceSession, icon: "session", tourId: "professor-session" },
      { label: "Grading sheet", href: routes.gradingSheet, icon: "grading", tourId: "professor-grading" },
      { label: "Minutes", href: routes.minutesPreview, icon: "minutes", tourId: "professor-minutes" },
    ],
  },
];

export const adminNav: NavGroup = {
  title: "Administration",
  items: [
    { label: "Editions", href: routes.editionAdmin, icon: "editions", tourId: "admin-editions" },
    { label: "Students", href: routes.studentsAdmin, icon: "students", tourId: "admin-students" },
    { label: "Professors", href: routes.professorsAdmin, icon: "professors", tourId: "admin-professors" },
    { label: "Login activity", href: routes.loginActivity, icon: "activity", tourId: "admin-activity" },
  ],
};
