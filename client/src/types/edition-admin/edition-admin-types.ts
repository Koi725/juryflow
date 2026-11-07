import type { Course, EditionComparison, EditionSettings } from "@/types/edition/edition-types";

export type EditionAdminView = {
  courses: Course[];
  comparison: EditionComparison[];
  settings: EditionSettings;
};
