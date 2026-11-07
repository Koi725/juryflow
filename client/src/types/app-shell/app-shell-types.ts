export type NavItem = {
  label: string;
  href: string;
};

export type NavGroup = {
  title: string;
  items: NavItem[];
};

/** "account" pages are open to every signed-in user. */
export type ShellArea = "student" | "professor" | "admin" | "account";
