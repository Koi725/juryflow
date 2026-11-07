import type { Course, EditionComparisonRow } from "@/types/edition/edition-types";

export type ComparisonView = {
  /** The courses the caller has editions in (the course list endpoint is admin-only). */
  courses: Course[];
  courseId: number | null;
  rows: EditionComparisonRow[];
};

export type BarRow = {
  label: string;
  value: number;
};
