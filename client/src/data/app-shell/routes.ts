/** Every screen path. Pages are opened with query parameters because the app is a static export. */
export const routes = {
  login: "/login/",
  studentDashboard: "/student/",
  proposalForm: "/student/proposal/",
  projectDetail: "/student/project/",
  deliverableSubmission: "/student/project/deliverable/",
  professorDashboard: "/professor/",
  proposalReview: "/professor/proposal-review/",
  deliverableReview: "/professor/deliverable-review/",
  defenceScheduling: "/professor/defence-scheduling/",
  defenceSession: "/professor/defence-session/",
  gradingSheet: "/professor/grading/",
  minutesPreview: "/professor/minutes/",
  editionComparison: "/professor/comparison/",
  projectDetailStaff: "/professor/project/",
  editionAdmin: "/admin/editions/",
  studentsAdmin: "/admin/students/",
  professorsAdmin: "/admin/professors/",
  loginActivity: "/admin/login-activity/",
  account: "/account/",
  devScreens: "/dev/screens/",
} as const;

export function homeFor(role: "STUDENT" | "PROFESSOR"): string {
  return role === "STUDENT" ? routes.studentDashboard : routes.professorDashboard;
}
