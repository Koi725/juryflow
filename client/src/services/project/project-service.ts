import type { Actor } from "@/types/common/common-types";
import type {
  ProjectDetail,
  MyGrade,
  ProjectEvent,
  ProposalDecision,
  ProposalInput,
  SupervisedProject,
  WorkflowState,
} from "@/types/project/project-types";
import type { Student } from "@/types/student/student-types";

export interface ProjectService {
  /** The caller's projects, newest first. A rejected project stays as history. */
  listMyProjects(actor: Actor): Promise<ProjectDetail[]>;
  /** The project of the calling student, if any: the newest one that is not rejected. */
  getMyProject(actor: Actor): Promise<ProjectDetail | null>;
  getProject(actor: Actor, projectId: number): Promise<ProjectDetail>;
  listEvents(actor: Actor, projectId: number): Promise<ProjectEvent[]>;

  /** Professors: every project in one of the states. */
  listByStates(actor: Actor, states: WorkflowState[]): Promise<ProjectDetail[]>;
  /** Projects the professor supervises, with the actions waiting for them. */
  listSupervised(actor: Actor): Promise<SupervisedProject[]>;

  /** Students of the edition who can still join a new group (plus the members of the caller's own project). */
  listCandidateMembers(actor: Actor, editionId: number): Promise<Student[]>;
  createProposal(actor: Actor, input: ProposalInput): Promise<ProjectDetail>;
  /** After "changes requested": edit and resubmit. */
  resubmitProposal(actor: Actor, projectId: number, input: ProposalInput): Promise<ProjectDetail>;

  startEvaluation(actor: Actor, projectId: number): Promise<ProjectDetail>;
  /** A student member's own final grade. Answers 409 GRADE_NOT_AVAILABLE until the project is closed. */
  getMyGrade(actor: Actor, projectId: number): Promise<MyGrade>;
  /** Admin: change the supervisor, only before the defence is scheduled (409 SUPERVISOR_CHANGE_NOT_ALLOWED after). */
  reassignSupervisor(actor: Actor, projectId: number, supervisorId: number): Promise<ProjectDetail>;

  decideProposal(actor: Actor, projectId: number, decision: ProposalDecision): Promise<ProjectDetail>;
}
