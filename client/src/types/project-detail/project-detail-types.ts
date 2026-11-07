import type { DeliverableRow } from "@/types/deliverable/deliverable-types";
import type { ProjectDetail, ProjectEvent } from "@/types/project/project-types";

export type ProjectDetailView = {
  project: ProjectDetail | null;
  rows: DeliverableRow[];
  events: ProjectEvent[];
};
