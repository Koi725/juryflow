import type { LifecycleStep } from "@/services/project/project-stepper";
import type { WorkflowState } from "@/types/project/project-types";

export const workflowContent = {
  card: "Where the project is",
  cardInfo: "Every project follows the same eight steps. A tick means the step is done; the highlighted step is where the project is now.",
  listLabel: "Project lifecycle",
  stepStatus: { done: "done", current: "current step", todo: "to do", stopped: "stopped here" },
  steps: {
    proposal: "Proposal",
    evaluation: "Evaluation",
    supervisor: "Supervisor",
    deliverables: "Deliverables",
    finalSubmission: "Final submission",
    defence: "Defence",
    grading: "Grading",
    closed: "Closed",
  } satisfies Record<LifecycleStep, string>,
  next: {
    card: "What happens next",
    cardInfo: "Who has to act next, and what they need to do. It changes every time the project moves to a new state.",
    actorLabel: "Next to act",
  },
};

export type WhatNext = { actor: string; title: string; body: string };

export const whatNext: Record<WorkflowState, WhatNext> = {
  PROPOSED: {
    actor: "A professor",
    title: "The evaluation starts",
    body: "A professor opens the proposal and starts the evaluation. The group has nothing to do meanwhile.",
  },
  UNDER_EVALUATION: {
    actor: "The evaluating professor",
    title: "A decision is coming",
    body: "The professor approves the proposal, rejects it or asks for changes, and writes a comment for the group.",
  },
  CHANGES_REQUESTED: {
    actor: "The group",
    title: "Edit and resubmit the proposal",
    body: "Read the evaluator's comment, change the proposal (the members too, if needed) and submit it again.",
  },
  REJECTED: {
    actor: "Nobody",
    title: "This project has stopped",
    body: "The proposal was not accepted. The students are free to propose another project.",
  },
  APPROVED: {
    actor: "The evaluating professor or an administrator",
    title: "A supervisor is assigned",
    body: "Approving a proposal includes choosing the professor who will supervise the group.",
  },
  SUPERVISOR_ASSIGNED: {
    actor: "The group",
    title: "Submit the first deliverable",
    body: "Upload the work for the first milestone before its deadline. The supervisor reviews it.",
  },
  IN_PROGRESS: {
    actor: "The group and the supervisor",
    title: "Submit milestones, then the final work",
    body: "The group submits each milestone and the supervisor comments and acknowledges it. The final submission belongs to the milestone of type Final.",
  },
  FINAL_SUBMITTED: {
    actor: "The supervisor",
    title: "Schedule the defence",
    body: "Pick a date and a room and name exactly three different professors as the jury.",
  },
  DEFENCE_SCHEDULED: {
    actor: "The jury",
    title: "Hold the defence",
    body: "At the defence a jury member records who attended and for how long, then closes the session record.",
  },
  DEFENDED: {
    actor: "The three jury members",
    title: "Grade every student",
    body: "Each member scores every student on every criterion and submits their sheet. When the third one submits, the final grades are fixed.",
  },
  GRADED: {
    actor: "A jury member or an administrator",
    title: "Close the project",
    body: "Check the minutes, download the PDF and close the project. Students can then read their final grade.",
  },
  CLOSED: {
    actor: "Nobody",
    title: "Everything is done",
    body: "The minutes are signed off. Students read their final grade on their project page.",
  },
};
