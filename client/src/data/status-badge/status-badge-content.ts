import type { StatusInfo } from "@/types/status-badge/status-badge-types";
import type { WorkflowState } from "@/types/project/project-types";

export const statusContent: Record<WorkflowState, StatusInfo> = {
  PROPOSED: { label: "Proposed", tone: "neutral" },
  UNDER_EVALUATION: { label: "Under evaluation", tone: "accent" },
  CHANGES_REQUESTED: { label: "Changes requested", tone: "warning" },
  REJECTED: { label: "Rejected", tone: "danger" },
  APPROVED: { label: "Approved", tone: "success" },
  SUPERVISOR_ASSIGNED: { label: "Supervisor assigned", tone: "success" },
  IN_PROGRESS: { label: "In progress", tone: "accent" },
  FINAL_SUBMITTED: { label: "Final submitted", tone: "accent" },
  DEFENCE_SCHEDULED: { label: "Defence scheduled", tone: "warning" },
  DEFENDED: { label: "Defended", tone: "accent" },
  GRADED: { label: "Graded", tone: "success" },
  CLOSED: { label: "Closed", tone: "neutral" },
};
