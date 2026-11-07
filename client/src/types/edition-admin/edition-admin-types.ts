import type { Course, Edition, EditionSettings } from "@/types/edition/edition-types";

export type EditionAdminView = {
  courses: Course[];
  editions: Edition[];
  /** Null when no edition exists yet (a fresh server). */
  settings: EditionSettings | null;
};
