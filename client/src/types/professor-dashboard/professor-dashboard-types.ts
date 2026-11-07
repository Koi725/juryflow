import type { DefenceWithProject } from "@/services/defence/defence-service";
import type { ReviewItem } from "@/services/deliverable/deliverable-service";
import type { ProjectDetail } from "@/types/project/project-types";

export type ProfessorDashboardView = {
  pending: ProjectDetail[];
  supervised: ProjectDetail[];
  awaiting: ReviewItem[];
  juries: DefenceWithProject[];
};
