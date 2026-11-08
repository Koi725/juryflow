/** The icon of a navigation entry (see components/app-shell/nav-icons.ts). */
export type NavIconName =
  | "dashboard"
  | "proposal"
  | "project"
  | "upload"
  | "review"
  | "comparison"
  | "schedule"
  | "session"
  | "grading"
  | "minutes"
  | "editions"
  | "students"
  | "professors"
  | "activity";

export type NavItem = {
  label: string;
  href: string;
  icon: NavIconName;
  /** Marks the entry for the guided tour (data-tour attribute). */
  tourId: string;
};

export type NavGroup = {
  title: string;
  items: NavItem[];
};

/** "account" pages are open to every signed-in user. */
export type ShellArea = "student" | "professor" | "admin" | "account";
