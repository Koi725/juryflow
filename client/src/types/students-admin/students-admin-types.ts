import type { Edition } from "@/types/edition/edition-types";
import type { Student } from "@/types/student/student-types";

export type StudentsAdminView = {
  editions: Edition[];
  enrolled: Student[];
  /** Students that could still be enrolled (not yet in the selected edition). */
  available: Student[];
};

export type ActiveFilter = "all" | "active" | "inactive";
