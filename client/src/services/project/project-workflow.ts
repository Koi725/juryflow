import type { ProposalDecisionKind, WorkflowState } from "@/types/project/project-types";

/** The explicit state machine: every allowed transition, nothing else. */
export const ALLOWED_TRANSITIONS: Record<WorkflowState, readonly WorkflowState[]> = {
  PROPOSED: ["UNDER_EVALUATION"],
  UNDER_EVALUATION: ["APPROVED", "REJECTED", "CHANGES_REQUESTED"],
  CHANGES_REQUESTED: ["PROPOSED"],
  REJECTED: [],
  APPROVED: ["SUPERVISOR_ASSIGNED"],
  SUPERVISOR_ASSIGNED: ["IN_PROGRESS"],
  IN_PROGRESS: ["FINAL_SUBMITTED"],
  FINAL_SUBMITTED: ["DEFENCE_SCHEDULED"],
  DEFENCE_SCHEDULED: ["DEFENDED"],
  DEFENDED: ["GRADED"],
  GRADED: ["CLOSED"],
  CLOSED: [],
};

export function nextStates(from: WorkflowState): readonly WorkflowState[] {
  return ALLOWED_TRANSITIONS[from];
}

export function canTransition(from: WorkflowState, to: WorkflowState): boolean {
  return ALLOWED_TRANSITIONS[from].includes(to);
}

export function isTerminal(state: WorkflowState): boolean {
  return ALLOWED_TRANSITIONS[state].length === 0;
}

/** The state a decision on a proposal leads to. */
export const DECISION_TARGET: Record<ProposalDecisionKind, WorkflowState> = {
  APPROVE: "APPROVED",
  REJECT: "REJECTED",
  REQUEST_CHANGES: "CHANGES_REQUESTED",
};

/** Decisions the evaluator may take now. Only a proposal under evaluation can be decided. */
export function allowedDecisions(state: WorkflowState): ProposalDecisionKind[] {
  return (Object.keys(DECISION_TARGET) as ProposalDecisionKind[]).filter((decision) =>
    canTransition(state, DECISION_TARGET[decision]),
  );
}

/** Projects whose group members are still bound to them (a rejected project frees its students). */
export function occupiesStudents(state: WorkflowState): boolean {
  return state !== "REJECTED";
}

const MAIN_PATH: readonly WorkflowState[] = [
  "PROPOSED",
  "UNDER_EVALUATION",
  "APPROVED",
  "SUPERVISOR_ASSIGNED",
  "IN_PROGRESS",
  "FINAL_SUBMITTED",
  "DEFENCE_SCHEDULED",
  "DEFENDED",
  "GRADED",
  "CLOSED",
];

/** The admin may reassign the supervisor until the defence is scheduled (the server enforces it). */
export function canReassignSupervisor(state: WorkflowState): boolean {
  return state === "SUPERVISOR_ASSIGNED" || state === "IN_PROGRESS" || state === "FINAL_SUBMITTED";
}

export type TimelineStep = { state: WorkflowState; status: "done" | "current" | "todo" };

/**
 * The steps shown on the project timeline. A project that was sent back or rejected
 * shows that side step right after the evaluation instead of the later steps being "done".
 */
export function timelineSteps(current: WorkflowState): TimelineStep[] {
  if (current === "CHANGES_REQUESTED" || current === "REJECTED") {
    const head: TimelineStep[] = [
      { state: "PROPOSED", status: "done" },
      { state: "UNDER_EVALUATION", status: "done" },
      { state: current, status: "current" },
    ];
    return current === "REJECTED" ? head : [...head, ...MAIN_PATH.slice(2).map((state) => ({ state, status: "todo" as const }))];
  }
  const index = MAIN_PATH.indexOf(current);
  return MAIN_PATH.map((state, i) => ({ state, status: i < index ? "done" : i === index ? "current" : "todo" }));
}
