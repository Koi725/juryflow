import type { TourRole, TourStep } from "@/types/tour/tour-types";

export const tourContent = {
  dialog: "Guided tour",
  next: "Next",
  back: "Back",
  skip: "Skip the tour",
  finish: "Done",
  progress: (current: number, total: number) => `Step ${current} of ${total}`,
  /** Per-user key; the value "done" means the tour was finished or skipped. */
  storagePrefix: "juryflow.tour.",
  /** Set to "1" to switch the first-run tour off (automated tests and screenshots do). */
  disableKey: "juryflow.tour.disabled",
};

const welcome = (who: string): TourStep => ({
  target: null,
  title: "Welcome to JuryFlow",
  body: `A short tour of the places ${who} use most. Skip it whenever you like; you can restart it from the Help menu.`,
});

const palette: TourStep = {
  target: "palette",
  title: "Jump anywhere",
  body: "Press Ctrl+K (Cmd+K on a Mac) to open the command palette and go to any screen by typing its name.",
};

const help: TourStep = {
  target: "help",
  title: "Help is one click away",
  body: "The Help menu, or the F1 key, explains the screen you are on and lists the key terms. It is also where you restart this tour.",
};

export const tourSteps: Record<TourRole, TourStep[]> = {
  student: [
    welcome("students"),
    {
      target: "student-dashboard",
      title: "Your dashboard",
      body: "Your project's status, supervisor and next deadline at a glance, with a list of everything that happened lately.",
    },
    {
      target: "student-proposal",
      title: "Propose a project",
      body: "Describe your theme and add your group (2 to 5 students). There is no sign-up: your account was created by an administrator.",
    },
    {
      target: "student-deliverable",
      title: "Submit your work",
      body: "Upload each milestone and the final submission before its deadline. Your supervisor reviews what you send.",
    },
    palette,
    help,
  ],
  professor: [
    welcome("professors"),
    {
      target: "professor-dashboard",
      title: "Your dashboard",
      body: "Proposals waiting for you, the projects you supervise and the juries you sit on, with what each one needs from you.",
    },
    {
      target: "professor-proposals",
      title: "Decide on proposals",
      body: "Start an evaluation, then approve (and choose a supervisor), reject or ask for changes.",
    },
    {
      target: "professor-deliverables",
      title: "Review deliverables",
      body: "Comment on what your groups submit and acknowledge it once it is good.",
    },
    {
      target: "professor-scheduling",
      title: "Run the defence",
      body: "Schedule the defence with a jury of exactly three professors, record the session, then grade.",
    },
    {
      target: "professor-grading",
      title: "Grade with your jury",
      body: "Every jury member scores every student on every criterion. A sheet is locked once you submit it.",
    },
    help,
  ],
  admin: [
    welcome("administrators"),
    {
      target: "professor-proposals",
      title: "Projects and proposals",
      body: "Administrators can see every project and decide on proposals like any professor.",
    },
    {
      target: "admin-editions",
      title: "Editions, milestones and criteria",
      body: "Create the course edition, set the milestones and the grading criteria. The criteria weights must total 100 and lock once grading starts.",
    },
    {
      target: "admin-students",
      title: "Register and enrol students",
      body: "Students cannot sign up: you create their accounts here, one by one or from a spreadsheet, and enrol them in an edition.",
    },
    {
      target: "admin-professors",
      title: "Professors and administrators",
      body: "Create professor accounts and give or remove administrator rights.",
    },
    palette,
    help,
  ],
};
