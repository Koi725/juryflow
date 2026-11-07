import type { PersonRef } from "@/types/common/common-types";

export const WORKFLOW_STATES = [
  "PROPOSED",
  "UNDER_EVALUATION",
  "CHANGES_REQUESTED",
  "REJECTED",
  "APPROVED",
  "SUPERVISOR_ASSIGNED",
  "IN_PROGRESS",
  "FINAL_SUBMITTED",
  "DEFENCE_SCHEDULED",
  "DEFENDED",
  "GRADED",
  "CLOSED",
] as const;

export type WorkflowState = (typeof WORKFLOW_STATES)[number];

export type ProjectDetail = {
  id: number;
  editionId: number;
  theme: string;
  summary: string;
  state: WorkflowState;
  members: PersonRef[];
  supervisor: PersonRef | null;
  /** Last comment written by the evaluator (changes requested / rejected). */
  reviewComment: string | null;
  createdAt: string;
  updatedAt: string;
};

export type ProjectEvent = {
  id: number;
  projectId: number;
  at: string;
  actor: PersonRef;
  action: string;
  fromState: WorkflowState | null;
  toState: WorkflowState | null;
  comment: string | null;
};

export type ProposalInput = {
  /** The edition the group works in (the server holds many editions). */
  editionId: number;
  theme: string;
  summary: string;
  /** Student user ids, the author included. */
  memberIds: number[];
};

/** A project a professor supervises, with the actions waiting for them (GET /api/projects/supervised). */
export type SupervisedProject = {
  project: ProjectDetail;
  awaitingReview: boolean;
  needsDefence: boolean;
};

export type ProposalDecisionKind = "APPROVE" | "REJECT" | "REQUEST_CHANGES";

export type ProposalDecision = {
  decision: ProposalDecisionKind;
  comment: string;
  supervisorId?: number;
};

/** Project as held by the mock store (members and supervisor by id). */
export type ProjectRecord = {
  id: number;
  editionId: number;
  theme: string;
  summary: string;
  state: WorkflowState;
  memberIds: number[];
  supervisorId: number | null;
  reviewComment: string | null;
  createdAt: string;
  updatedAt: string;
};

export type ProjectEventRecord = Omit<ProjectEvent, "actor"> & { actorId: number };

/** GET /api/projects/{id}/my-grade: the caller's own final grade, available once the project is closed. */
export type MyGrade = {
  studentId: number;
  finalGrade: number | null;
  /** The top of the grade scale (20). */
  scale: number;
  closedAt: string;
};
