import type { HttpClient } from "@/services/common/http-client";
import { withFieldNames } from "@/services/common/field-names";
import type { ProjectService } from "@/services/project/project-service";
import type { Actor } from "@/types/common/common-types";
import type { MyGrade, ProjectDetail, ProjectEvent, ProposalDecision, ProposalInput, SupervisedProject, WorkflowState } from "@/types/project/project-types";
import type { Student } from "@/types/student/student-types";

const FORM_FIELDS = { memberIds: "members" };

/** Proposals, evaluation and the project history from /api/projects. The caller is known from the token, so `actor` is unused. */
export class HttpProjectService implements ProjectService {
  constructor(private readonly http: HttpClient) {}

  listMyProjects(_actor: Actor): Promise<ProjectDetail[]> {
    return this.http.get<ProjectDetail[]>("/api/projects/mine");
  }

  async getMyProject(actor: Actor): Promise<ProjectDetail | null> {
    const mine = await this.listMyProjects(actor);
    return mine.find((project) => project.state !== "REJECTED") ?? null;
  }

  getProject(_actor: Actor, projectId: number): Promise<ProjectDetail> {
    return this.http.get<ProjectDetail>(`/api/projects/${projectId}`);
  }

  listEvents(_actor: Actor, projectId: number): Promise<ProjectEvent[]> {
    return this.http.get<ProjectEvent[]>(`/api/projects/${projectId}/events`);
  }

  listByStates(_actor: Actor, states: WorkflowState[]): Promise<ProjectDetail[]> {
    return this.http.get<ProjectDetail[]>("/api/projects", { states: states.join(",") });
  }

  listSupervised(_actor: Actor): Promise<SupervisedProject[]> {
    return this.http.get<SupervisedProject[]>("/api/projects/supervised");
  }

  listCandidateMembers(_actor: Actor, editionId: number): Promise<Student[]> {
    return this.http.get<Student[]>("/api/projects/candidates", { editionId });
  }

  createProposal(_actor: Actor, input: ProposalInput): Promise<ProjectDetail> {
    return withFieldNames(FORM_FIELDS, () =>
      this.http.post<ProjectDetail>("/api/projects", {
        json: { editionId: input.editionId, theme: input.theme.trim(), summary: input.summary.trim(), memberIds: input.memberIds },
      }),
    );
  }

  resubmitProposal(_actor: Actor, projectId: number, input: ProposalInput): Promise<ProjectDetail> {
    return withFieldNames(FORM_FIELDS, () =>
      this.http.put<ProjectDetail>(`/api/projects/${projectId}`, {
        json: { theme: input.theme.trim(), summary: input.summary.trim(), memberIds: input.memberIds },
      }),
    );
  }

  startEvaluation(_actor: Actor, projectId: number): Promise<ProjectDetail> {
    return this.http.post<ProjectDetail>(`/api/projects/${projectId}/evaluation`);
  }

  getMyGrade(_actor: Actor, projectId: number): Promise<MyGrade> {
    return this.http.get<MyGrade>(`/api/projects/${projectId}/my-grade`);
  }

  async reassignSupervisor(actor: Actor, projectId: number, supervisorId: number): Promise<ProjectDetail> {
    await this.http.put(`/api/projects/${projectId}/supervisor`, { json: { supervisorId } });
    return this.getProject(actor, projectId);
  }

  decideProposal(_actor: Actor, projectId: number, decision: ProposalDecision): Promise<ProjectDetail> {
    return this.http.post<ProjectDetail>(`/api/projects/${projectId}/decision`, {
      json: {
        decision: decision.decision,
        comment: decision.comment.trim() || null,
        supervisorId: decision.decision === "APPROVE" ? decision.supervisorId : null,
      },
    });
  }
}
