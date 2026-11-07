import type { Actor } from "@/types/common/common-types";
import type {
  ProjectDetail,
  ProjectEvent,
  ProposalDecision,
  ProposalInput,
  WorkflowState,
} from "@/types/project/project-types";
import type { Student } from "@/types/student/student-types";

export interface ProjectService {
  /** The project of the calling student, if any. A rejected project does not count. */
  getMyProject(actor: Actor): Promise<ProjectDetail | null>;
  getProject(actor: Actor, projectId: number): Promise<ProjectDetail>;
  listEvents(actor: Actor, projectId: number): Promise<ProjectEvent[]>;

  /** Professors: every project in one of the states. */
  listByStates(actor: Actor, states: WorkflowState[]): Promise<ProjectDetail[]>;
  listSupervisedBy(actor: Actor): Promise<ProjectDetail[]>;

  /** Students who can still join a new group (plus the members of the caller's own project). */
  listCandidateMembers(actor: Actor): Promise<Student[]>;
  createProposal(actor: Actor, input: ProposalInput): Promise<ProjectDetail>;
  /** After "changes requested": edit and resubmit. */
  resubmitProposal(actor: Actor, projectId: number, input: ProposalInput): Promise<ProjectDetail>;

  startEvaluation(actor: Actor, projectId: number): Promise<ProjectDetail>;
  decideProposal(actor: Actor, projectId: number, decision: ProposalDecision): Promise<ProjectDetail>;
}
