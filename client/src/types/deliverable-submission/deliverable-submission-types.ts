import type { DeliverableRow } from "@/types/deliverable/deliverable-types";
import type { ProjectDetail } from "@/types/project/project-types";

export type DeliverableSubmissionView = {
  project: ProjectDetail;
  rows: DeliverableRow[];
};
