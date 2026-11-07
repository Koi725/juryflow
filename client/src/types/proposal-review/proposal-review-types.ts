import type { ProjectDetail, ProjectEvent } from "@/types/project/project-types";
import type { UserResponse } from "@/types/user/user-types";

export type ProposalReviewView = {
  pending: ProjectDetail[];
  project: ProjectDetail | null;
  events: ProjectEvent[];
  professors: UserResponse[];
};
