import type { Course, EditionComparison, EditionSettings } from "@/types/edition/edition-types";

export type EditionAdminView = {
  courses: Course[];
  comparison: EditionComparison[];
  /** Null when no edition exists yet (a fresh server). */
  settings: EditionSettings | null;
};
