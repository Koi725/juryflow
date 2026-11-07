import { requireProfessor } from "@/services/common/access";
import type { MockUserStore } from "@/services/common/mock-user-store";
import { ConflictError, ForbiddenError, ValidationError } from "@/services/common/service-errors";
import type { MockDefenceService } from "@/services/defence/mock-defence-service";
import type { EditionService } from "@/services/edition/edition-service";
import { finalGrades, GRADE_SCALE } from "@/services/grading/grade-calculator";
import type { GradingService } from "@/services/grading/grading-service";
import { validateScores } from "@/services/grading/grading-validation";
import type { MockProjectService } from "@/services/project/mock-project-service";
import type { Actor } from "@/types/common/common-types";
import type { FinalGrade, GradingSheet, MemberScores, ScoreMatrix, ScoreRecord } from "@/types/grading/grading-types";

const GRADING_STATES = ["DEFENDED", "GRADED", "CLOSED"];

export class MockGradingService implements GradingService {
  private records: ScoreRecord[];
  private submittedEditions = new Set<number>();

  constructor(
    seed: ScoreRecord[],
    private readonly projects: MockProjectService,
    private readonly defences: MockDefenceService,
    private readonly editions: EditionService,
    private readonly users: MockUserStore,
  ) {
    this.records = seed.map((r) => ({ ...r, scores: clone(r.scores) }));
  }

  async getSheet(actor: Actor, projectId: number): Promise<GradingSheet> {
    requireProfessor(actor);
    const project = this.gradedProject(projectId);
    const juryIds = this.defences.juryOf(projectId);
    const readable = juryIds.includes(actor.userId) || actor.admin || project.supervisor?.id === actor.userId;
    if (!readable) throw new ForbiddenError("Only the jury, the supervisor or an administrator can see the grading sheet");

    const settings = await this.editions.getSettings(project.editionId);
    const members: MemberScores[] = juryIds.map((id) => {
      const record = this.recordOf(projectId, id);
      const visible = id === actor.userId || record?.submitted;
      return { member: this.users.personRef(id), submitted: record?.submitted ?? false, scores: visible ? clone(record?.scores ?? {}) : null };
    });

    return {
      projectId,
      projectTitle: project.theme,
      projectState: project.state,
      criteria: settings.criteria,
      scale: { ...GRADE_SCALE },
      students: project.members,
      members,
      callerId: actor.userId,
      complete: members.length > 0 && members.every((m) => m.submitted),
    };
  }

  async saveScores(actor: Actor, projectId: number, scores: ScoreMatrix): Promise<GradingSheet> {
    await this.write(actor, projectId, scores, false);
    return this.getSheet(actor, projectId);
  }

  async submitScores(actor: Actor, projectId: number, scores: ScoreMatrix): Promise<GradingSheet> {
    await this.write(actor, projectId, scores, true);
    const everyoneSubmitted = this.defences.juryOf(projectId).every((id) => this.recordOf(projectId, id)?.submitted);
    if (everyoneSubmitted) {
      this.projects.applyTransition(actor, projectId, "GRADED", "All jury members submitted their scores");
    } else {
      this.projects.recordAction(actor.userId, projectId, "Submitted jury scores");
    }
    return this.getSheet(actor, projectId);
  }

  async getFinalGrades(actor: Actor, projectId: number): Promise<FinalGrade[]> {
    return this.finalsFor(await this.getSheet(actor, projectId));
  }

  /**
   * True once a jury member submitted a sheet in the edition: its criteria are then locked (as on the server).
   * Only sheets submitted while the mock runs count: the seeded demo sheets predate the rule, and counting them
   * would lock the demo edition before anyone could try the criteria editor.
   */
  hasSubmittedSheet(editionId: number): boolean {
    return this.submittedEditions.has(editionId);
  }

  /** Final grades of a sheet, using only the scores the caller may see. */
  finalsFor(sheet: GradingSheet): FinalGrade[] {
    return finalGrades(sheet.criteria, sheet.students, sheet.members.map((m) => (m.submitted || m.member.id === sheet.callerId ? m.scores : null)));
  }

  // ---- internals --------------------------------------------------------------------------

  private async write(actor: Actor, projectId: number, scores: ScoreMatrix, submit: boolean): Promise<void> {
    requireProfessor(actor);
    const project = this.gradedProject(projectId);
    if (!this.defences.juryOf(projectId).includes(actor.userId)) throw new ForbiddenError("Only jury members can grade");
    if (project.state !== "DEFENDED") throw new ConflictError("Grading is not open for this project", "GRADING_NOT_OPEN");
    if (this.recordOf(projectId, actor.userId)?.submitted) throw new ConflictError("You already submitted your scores", "ALREADY_SUBMITTED");

    const settings = await this.editions.getSettings(project.editionId);
    const errors = validateScores(scores, project.members, settings.criteria, submit);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    this.records = this.records.filter((r) => !(r.projectId === projectId && r.memberId === actor.userId));
    this.records.push({ projectId, memberId: actor.userId, submitted: submit, scores: clone(scores) });
    if (submit) this.submittedEditions.add(project.editionId);
  }

  private gradedProject(projectId: number) {
    const project = this.projects.peek(projectId);
    if (!GRADING_STATES.includes(project.state)) throw new ConflictError("The defence did not take place yet", "DEFENCE_NOT_HELD");
    return project;
  }

  private recordOf(projectId: number, memberId: number): ScoreRecord | undefined {
    return this.records.find((r) => r.projectId === projectId && r.memberId === memberId);
  }
}

function clone(scores: ScoreMatrix): ScoreMatrix {
  return Object.fromEntries(Object.entries(scores).map(([student, row]) => [student, { ...row }]));
}
