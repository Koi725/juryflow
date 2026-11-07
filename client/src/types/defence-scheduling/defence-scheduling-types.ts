import type { DefenceWithProject } from "@/services/defence/defence-service";
import type { ProjectDetail } from "@/types/project/project-types";
import type { UserResponse } from "@/types/user/user-types";

export type DefenceSchedulingView = {
  ready: ProjectDetail[];
  defences: DefenceWithProject[];
  professors: UserResponse[];
};
