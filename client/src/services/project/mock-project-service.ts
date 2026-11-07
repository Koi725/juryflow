import { requireAdmin, requireProfessor, requireStudent } from "@/services/common/access";
import type { Clock } from "@/services/common/clock";
import type { MockUserStore } from "@/services/common/mock-user-store";
import { ConflictError, ForbiddenError, NotFoundError, ValidationError } from "@/services/common/service-errors";
import { canTransition, DECISION_TARGET, occupiesStudents } from "@/services/project/project-workflow";
import type { ProjectService } from "@/services/project/project-service";
import { validateDecision, validateProposal } from "@/services/project/project-validation";
import type { Actor } from "@/types/common/common-types";
import type {
  ProjectDetail,
  MyGrade,
  ProjectEvent,
  ProjectEventRecord,
  ProjectRecord,
  ProposalDecision,
  ProposalInput,
  SupervisedProject,
  WorkflowState,
} from "@/types/project/project-types";
import type { Student } from "@/types/student/student-types";

/** Before the defence is scheduled the admin may still change the supervisor. */
const REASSIGNABLE_STATES: WorkflowState[] = ["SUPERVISOR_ASSIGNED", "IN_PROGRESS", "FINAL_SUBMITTED"];

export class MockProjectService implements ProjectService {
  private projects: ProjectRecord[];
  private events: ProjectEventRecord[];
  private awaitingReviewProbe: (projectId: number) => boolean = () => false;
  private gradeProbe: (projectId: number, studentId: number) => Promise<number | null> = async () => null;

  constructor(
    seedProjects: ProjectRecord[],
    seedEvents: ProjectEventRecord[],
    private readonly users: MockUserStore,
    private readonly clock: Clock,
    private readonly editionId: number,
  ) {
    this.projects = seedProjects.map((p) => ({ ...p, memberIds: [...p.memberIds] }));
    this.events = seedEvents.map((e) => ({ ...e }));
  }

  // ---- public API -------------------------------------------------------------------------

  async listMyProjects(actor: Actor): Promise<ProjectDetail[]> {
    requireStudent(actor);
    return this.projects
      .filter((p) => p.memberIds.includes(actor.userId))
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id)
      .map((p) => this.toDetail(p));
  }

  async getMyProject(actor: Actor): Promise<ProjectDetail | null> {
    const mine = await this.listMyProjects(actor);
    return mine.find((p) => p.state !== "REJECTED") ?? null;
  }

  async getProject(actor: Actor, projectId: number): Promise<ProjectDetail> {
    return this.toDetail(this.readable(actor, projectId));
  }

  async listEvents(actor: Actor, projectId: number): Promise<ProjectEvent[]> {
    this.readable(actor, projectId);
    return this.events
      .filter((e) => e.projectId === projectId)
      .sort((a, b) => b.at.localeCompare(a.at) || b.id - a.id)
      .map((e) => ({
        id: e.id,
        projectId: e.projectId,
        at: e.at,
        actor: this.users.personRef(e.actorId),
        action: e.action,
        fromState: e.fromState,
        toState: e.toState,
        comment: e.comment,
      }));
  }

  async listByStates(actor: Actor, states: WorkflowState[]): Promise<ProjectDetail[]> {
    requireProfessor(actor);
    return this.projects.filter((p) => states.includes(p.state)).map((p) => this.toDetail(p));
  }

  async listSupervised(actor: Actor): Promise<SupervisedProject[]> {
    requireProfessor(actor);
    return this.projects
      .filter((p) => p.supervisorId === actor.userId)
      .map((p) => ({
        project: this.toDetail(p),
        awaitingReview: this.awaitingReviewProbe(p.id),
        needsDefence: p.state === "FINAL_SUBMITTED",
      }));
  }

  async listCandidateMembers(actor: Actor, editionId: number): Promise<Student[]> {
    requireStudent(actor);
    if (editionId !== this.editionId) return [];
    const busy = new Set(this.projects.filter((p) => occupiesStudents(p.state)).flatMap((p) => p.memberIds));
    const own = this.projects.find((p) => p.memberIds.includes(actor.userId) && p.state === "CHANGES_REQUESTED");
    own?.memberIds.forEach((id) => busy.delete(id));
    return this.users
      .byRole("STUDENT")
      .filter((u) => u.active && !busy.has(u.id))
      .map((u) => ({
        id: u.id,
        studentNumber: u.studentNumber ?? "",
        username: u.username,
        fullName: u.fullName,
        email: u.email,
        active: u.active,
      }));
  }

  async createProposal(actor: Actor, input: ProposalInput): Promise<ProjectDetail> {
    requireStudent(actor);
    if (this.projects.some((p) => p.memberIds.includes(actor.userId) && occupiesStudents(p.state))) {
      throw new ConflictError("You already belong to a project in this edition", "ALREADY_IN_PROJECT");
    }
    const memberIds = input.memberIds.includes(actor.userId) ? input.memberIds : [actor.userId, ...input.memberIds];
    const clean = { ...input, memberIds };
    if (input.editionId !== this.editionId) throw new ValidationError({ editionId: "Unknown edition" });
    this.assertValidProposal(clean, null);

    const now = this.clock.now().toISOString();
    const project: ProjectRecord = {
      id: Math.max(0, ...this.projects.map((p) => p.id)) + 1,
      editionId: input.editionId,
      theme: clean.theme.trim(),
      summary: clean.summary.trim(),
      state: "PROPOSED",
      memberIds,
      supervisorId: null,
      reviewComment: null,
      createdAt: now,
      updatedAt: now,
    };
    this.projects.push(project);
    this.log(actor.userId, project.id, "Submitted proposal", null, "PROPOSED");
    return this.toDetail(project);
  }

  async resubmitProposal(actor: Actor, projectId: number, input: ProposalInput): Promise<ProjectDetail> {
    requireStudent(actor);
    const project = this.readable(actor, projectId);
    this.assertValidProposal(input, project);

    this.moveTo(project, "PROPOSED");
    Object.assign(project, {
      theme: input.theme.trim(),
      summary: input.summary.trim(),
      memberIds: [...input.memberIds],
      reviewComment: null,
    });
    this.log(actor.userId, project.id, "Resubmitted proposal", "CHANGES_REQUESTED", "PROPOSED");
    return this.toDetail(project);
  }

  async startEvaluation(actor: Actor, projectId: number): Promise<ProjectDetail> {
    requireProfessor(actor);
    const project = this.require(projectId);
    const from = project.state;
    this.moveTo(project, "UNDER_EVALUATION");
    this.log(actor.userId, project.id, "Started evaluation", from, "UNDER_EVALUATION");
    return this.toDetail(project);
  }

  async getMyGrade(actor: Actor, projectId: number): Promise<MyGrade> {
    requireStudent(actor);
    const project = this.readable(actor, projectId);
    if (project.state !== "CLOSED") {
      throw new ConflictError("Your final grade is available after the project is closed", "GRADE_NOT_AVAILABLE");
    }
    const closed = [...this.events].reverse().find((e) => e.projectId === projectId && e.toState === "CLOSED");
    return {
      studentId: actor.userId,
      finalGrade: await this.gradeProbe(projectId, actor.userId),
      scale: 20,
      closedAt: closed?.at ?? project.updatedAt,
    };
  }

  async reassignSupervisor(actor: Actor, projectId: number, supervisorId: number): Promise<ProjectDetail> {
    requireAdmin(actor);
    const project = this.require(projectId);
    const professor = this.users.find(supervisorId);
    if (!professor || professor.role !== "PROFESSOR" || !professor.active) throw new ValidationError({ supervisorId: "Choose an active professor" });
    if (!REASSIGNABLE_STATES.includes(project.state)) {
      throw new ConflictError("The supervisor can only be changed before the defence is scheduled", "SUPERVISOR_CHANGE_NOT_ALLOWED");
    }
    if (project.supervisorId === supervisorId) throw new ValidationError({ supervisorId: "This professor already supervises the project" });
    const oldId = project.supervisorId;
    const previous = oldId ? this.users.personRef(oldId).fullName : "-";
    project.supervisorId = supervisorId;
    project.updatedAt = this.clock.now().toISOString();
    this.log(actor.userId, projectId, "SUPERVISOR_REASSIGNED", null, null, `from ${previous} (#${oldId}) to ${professor.fullName} (#${professor.id})`);
    return this.toDetail(project);
  }

  async decideProposal(actor: Actor, projectId: number, decision: ProposalDecision): Promise<ProjectDetail> {
    requireProfessor(actor);
    const project = this.require(projectId);
    const errors = validateDecision(decision);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    const supervisor = decision.decision === "APPROVE" ? this.users.find(decision.supervisorId ?? -1) : undefined;
    if (decision.decision === "APPROVE" && (!supervisor || supervisor.role !== "PROFESSOR")) {
      throw new ValidationError({ supervisorId: "Choose a professor" });
    }

    const from = project.state;
    const target = DECISION_TARGET[decision.decision];
    this.moveTo(project, target);
    const comment = decision.comment.trim() || null;

    if (supervisor) {
      this.log(actor.userId, project.id, "Approved proposal", from, "APPROVED", comment);
      this.moveTo(project, "SUPERVISOR_ASSIGNED");
      project.supervisorId = supervisor.id;
      this.log(actor.userId, project.id, `Assigned supervisor ${supervisor.fullName}`, "APPROVED", "SUPERVISOR_ASSIGNED");
    } else {
      project.reviewComment = comment;
      const action = decision.decision === "REJECT" ? "Rejected proposal" : "Requested changes";
      this.log(actor.userId, project.id, action, from, target, comment);
    }
    return this.toDetail(project);
  }

  /** The grading mock tells a student's official final grade. */
  setGradeProbe(probe: (projectId: number, studentId: number) => Promise<number | null>): void {
    this.gradeProbe = probe;
  }

  /** The deliverable mock tells whether a project has a submission waiting for its supervisor. */
  setAwaitingReviewProbe(probe: (projectId: number) => boolean): void {
    this.awaitingReviewProbe = probe;
  }

  // ---- used by the other mock services (not part of the public interface) ----------------

  /** Moves a project to another state, refusing anything the state machine does not allow. */
  applyTransition(actor: Actor, projectId: number, to: WorkflowState, action: string, comment: string | null = null): ProjectDetail {
    const project = this.require(projectId);
    const from = project.state;
    this.moveTo(project, to);
    this.log(actor.userId, project.id, action, from, to, comment);
    return this.toDetail(project);
  }

  /** Writes a history entry for an action that does not change the state. */
  recordAction(actorId: number, projectId: number, action: string, comment: string | null = null): void {
    const project = this.require(projectId);
    project.updatedAt = this.clock.now().toISOString();
    this.log(actorId, projectId, action, null, null, comment);
  }

  /** Read access for the other mock services; callers do their own authorization. */
  peek(projectId: number): ProjectDetail {
    return this.toDetail(this.require(projectId));
  }

  all(): ProjectDetail[] {
    return this.projects.map((p) => this.toDetail(p));
  }

  // ---- internals --------------------------------------------------------------------------

  private require(projectId: number): ProjectRecord {
    const project = this.projects.find((p) => p.id === projectId);
    if (!project) throw new NotFoundError("Project not found");
    return project;
  }

  private readable(actor: Actor, projectId: number): ProjectRecord {
    const project = this.require(projectId);
    if (actor.role === "STUDENT" && !project.memberIds.includes(actor.userId)) {
      throw new ForbiddenError("You are not a member of this project");
    }
    return project;
  }

  private moveTo(project: ProjectRecord, to: WorkflowState): void {
    if (!canTransition(project.state, to)) {
      throw new ConflictError(`A project in state ${project.state} cannot move to ${to}`, "ILLEGAL_TRANSITION");
    }
    project.state = to;
    project.updatedAt = this.clock.now().toISOString();
  }

  private assertValidProposal(input: ProposalInput, own: ProjectRecord | null): void {
    const errors = validateProposal(input);
    const busy = new Set(
      this.projects.filter((p) => p !== own && occupiesStudents(p.state)).flatMap((p) => p.memberIds),
    );
    for (const id of input.memberIds) {
      const user = this.users.find(id);
      if (!user || user.role !== "STUDENT") errors.members = "Every member must be a registered student";
      else if (busy.has(id)) errors.members = `${user.fullName} already belongs to another project`;
    }
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);
  }

  private log(
    actorId: number,
    projectId: number,
    action: string,
    from: WorkflowState | null,
    to: WorkflowState | null,
    comment: string | null = null,
  ): void {
    this.events.push({
      id: Math.max(0, ...this.events.map((e) => e.id)) + 1,
      projectId,
      at: this.clock.now().toISOString(),
      actorId,
      action,
      fromState: from,
      toState: to,
      comment,
    });
  }

  private toDetail(project: ProjectRecord): ProjectDetail {
    return {
      id: project.id,
      editionId: project.editionId,
      theme: project.theme,
      summary: project.summary,
      state: project.state,
      members: project.memberIds.map((id) => this.users.personRef(id)),
      supervisor: project.supervisorId ? this.users.personRef(project.supervisorId) : null,
      reviewComment: project.reviewComment,
      createdAt: project.createdAt,
      updatedAt: project.updatedAt,
    };
  }
}
