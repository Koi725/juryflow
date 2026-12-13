import type { StatusInfo } from "@/types/status-badge/status-badge-types";
import type { WorkflowState } from "@/types/project/project-types";

export const statusContent: Record<WorkflowState, StatusInfo> = {
  PROPOSED: {
    label: "Proposed",
    tone: "neutral",
    description: "The group submitted its proposal. Next, a professor starts the evaluation.",
  },
  UNDER_EVALUATION: {
    label: "Under evaluation",
    tone: "accent",
    description: "A professor is reading the proposal. Next, it is approved, rejected or sent back for changes.",
  },
  CHANGES_REQUESTED: {
    label: "Changes requested",
    tone: "warning",
    description: "The evaluator asked for changes. Next, the group edits the proposal and submits it again.",
  },
  REJECTED: {
    label: "Rejected",
    tone: "danger",
    description: "The proposal was not accepted and the project stops here. The students are free to propose another project.",
  },
  APPROVED: {
    label: "Approved",
    tone: "success",
    description: "The proposal was accepted. Next, a supervisor is assigned.",
  },
  SUPERVISOR_ASSIGNED: {
    label: "Supervisor assigned",
    tone: "success",
    description: "A supervisor guides the group. Next, the group submits its first deliverable.",
  },
  IN_PROGRESS: {
    label: "In progress",
    tone: "accent",
    description: "The group works and submits milestone deliverables, which the supervisor reviews. Next, the final submission.",
  },
  FINAL_SUBMITTED: {
    label: "Final submitted",
    tone: "accent",
    description: "The final work is in. Next, the supervisor schedules the defence and the three-member jury.",
  },
  DEFENCE_SCHEDULED: {
    label: "Defence scheduled",
    tone: "warning",
    description: "Date, room and jury are set. Next, the defence takes place and a jury member closes the session record.",
  },
  DEFENDED: {
    label: "Defended",
    tone: "accent",
    description: "The defence took place. Next, each jury member scores every student.",
  },
  GRADED: {
    label: "Graded",
    tone: "success",
    description: "All three jury members submitted their scores and the final grades are fixed. Next, the project is closed.",
  },
  CLOSED: {
    label: "Closed",
    tone: "neutral",
    description: "The minutes are signed off and the project is finished. Students can read their final grade.",
  },
};
