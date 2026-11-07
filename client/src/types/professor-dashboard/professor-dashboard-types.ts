import type { DefenceWithProject } from "@/services/defence/defence-service";
import type { ReviewItem } from "@/services/deliverable/deliverable-service";
import type { ProjectDetail, SupervisedProject } from "@/types/project/project-types";

export type ProfessorDashboardView = {
  pending: ProjectDetail[];
  supervised: SupervisedProject[];
  awaiting: ReviewItem[];
  juries: DefenceWithProject[];
  /** Projects between supervisor assignment and the defence; only loaded for administrators. */
  active: ProjectDetail[];
};
