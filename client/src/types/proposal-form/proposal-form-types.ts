import type { ProjectDetail } from "@/types/project/project-types";
import type { Student } from "@/types/student/student-types";

export type ProposalFormView = {
  /** The student's own project when one exists. */
  project: ProjectDetail | null;
  candidates: Student[];
  /** The edition the proposal belongs to: the student's current one. */
  editionId: number;
};
