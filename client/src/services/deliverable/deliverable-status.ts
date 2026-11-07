import type { DeliverableRow } from "@/types/deliverable/deliverable-types";
import type { WorkflowState } from "@/types/project/project-types";

export type DeliverableStatus = "NOT_SUBMITTED" | "OVERDUE" | "WAITING" | "COMMENTED" | "ACKNOWLEDGED";

export function deliverableStatus(row: DeliverableRow, now: Date): DeliverableStatus {
  const { submission, milestone } = row;
  if (!submission) return new Date(milestone.deadline).getTime() < now.getTime() ? "OVERDUE" : "NOT_SUBMITTED";
  if (submission.status === "ACKNOWLEDGED") return "ACKNOWLEDGED";
  return submission.comments.length > 0 ? "COMMENTED" : "WAITING";
}

export type SubmitBlock = "STATE" | "ACKNOWLEDGED" | "DEADLINE";

/** Why a student cannot submit this milestone right now, or null when submitting is possible. */
export function submitBlock(state: WorkflowState, row: DeliverableRow, now: Date): SubmitBlock | null {
  if (state !== "SUPERVISOR_ASSIGNED" && state !== "IN_PROGRESS") return "STATE";
  if (row.submission?.status === "ACKNOWLEDGED") return "ACKNOWLEDGED";
  if (row.milestone.type === "FINAL" && now.getTime() > new Date(row.milestone.deadline).getTime()) return "DEADLINE";
  return null;
}
