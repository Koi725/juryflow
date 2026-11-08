import type { WorkflowState } from "@/types/project/project-types";

/** The lifecycle as the person sees it: eight steps from the proposal to the closed project. */
export const LIFECYCLE_STEPS = ["proposal", "evaluation", "supervisor", "deliverables", "finalSubmission", "defence", "grading", "closed"] as const;
export type LifecycleStep = (typeof LIFECYCLE_STEPS)[number];

export type StepStatus = "done" | "current" | "todo" | "stopped";

/** The step a project waits at ("current"); `stopped` marks a project that ended before finishing (rejected). */
const POSITION: Record<WorkflowState, { current: number; stopped?: boolean }> = {
  PROPOSED: { current: 1 },
  UNDER_EVALUATION: { current: 1 },
  CHANGES_REQUESTED: { current: 0 },
  REJECTED: { current: 1, stopped: true },
  APPROVED: { current: 2 },
  SUPERVISOR_ASSIGNED: { current: 3 },
  IN_PROGRESS: { current: 3 },
  FINAL_SUBMITTED: { current: 5 },
  DEFENCE_SCHEDULED: { current: 5 },
  DEFENDED: { current: 6 },
  GRADED: { current: 7 },
  CLOSED: { current: LIFECYCLE_STEPS.length },
};

/** Done steps are ticked, the current one is highlighted, the rest are still to come. */
export function lifecycleStatus(state: WorkflowState): { step: LifecycleStep; status: StepStatus }[] {
  const { current, stopped } = POSITION[state];
  return LIFECYCLE_STEPS.map((step, index) => ({
    step,
    status: index < current ? "done" : index === current ? (stopped ? "stopped" : "current") : "todo",
  }));
}

/** How far along the lifecycle a project is, from 0 to 1 (drives the progress line). */
export function lifecycleProgress(state: WorkflowState): number {
  const { current } = POSITION[state];
  return Math.min(1, current / (LIFECYCLE_STEPS.length - 1));
}
