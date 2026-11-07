import { requireProfessor } from "@/services/common/access";
import { ConflictError, ForbiddenError } from "@/services/common/service-errors";
import type { MockDefenceService } from "@/services/defence/mock-defence-service";
import type { EditionService } from "@/services/edition/edition-service";
import type { MockGradingService } from "@/services/grading/mock-grading-service";
import { GRADE_SCALE } from "@/services/grading/grade-calculator";
import type { MockUserStore } from "@/services/common/mock-user-store";
import type { MinutesService } from "@/services/minutes/minutes-service";
import type { MockProjectService } from "@/services/project/mock-project-service";
import type { Actor, DownloadedFile } from "@/types/common/common-types";
import type { MinutesDocument } from "@/types/minutes/minutes-types";

const MINUTES_STATES = ["DEFENDED", "GRADED", "CLOSED"];

export class MockMinutesService implements MinutesService {
  constructor(
    private readonly projects: MockProjectService,
    private readonly defences: MockDefenceService,
    private readonly grading: MockGradingService,
    private readonly editions: EditionService,
    private readonly users: MockUserStore,
  ) {}

  async getMinutes(actor: Actor, projectId: number): Promise<MinutesDocument> {
    requireProfessor(actor);
    const project = this.projects.peek(projectId);
    const defence = this.defences.defenceOf(projectId);
    const session = this.defences.sessionFor(projectId);
    if (!MINUTES_STATES.includes(project.state) || !defence || !session) {
      throw new ConflictError("The minutes are available after the defence session", "MINUTES_NOT_AVAILABLE");
    }

    const sheet = await this.grading.getSheet(actor, projectId);
    const settings = await this.editions.getSettings(project.editionId);
    return {
      projectId,
      projectState: project.state,
      projectTitle: project.theme,
      course: settings.edition.courseName,
      academicYear: settings.edition.academicYear,
      startsAt: defence.startsAt,
      room: defence.room,
      supervisor: project.supervisor,
      jury: defence.jury,
      attendance: session.attendance,
      times: session.times,
      behaviour: session.behaviour,
      finals: this.grading.finalsFor(sheet),
      scaleMax: GRADE_SCALE.max,
      durationMin: defence.durationMin,
      students: project.members.map((member) => ({ id: member.id, fullName: member.fullName, studentNumber: this.users.find(member.id)?.studentNumber ?? null })),
      criteria: sheet.criteria.map((criterion) => ({
        criterionId: criterion.id,
        name: criterion.name,
        weight: criterion.weight,
        scaleMin: criterion.scaleMin,
        scaleMax: criterion.scaleMax,
        averages: project.members.map((student) => {
          const given = sheet.members
            .filter((m) => m.submitted || m.member.id === sheet.callerId)
            .map((m) => m.scores?.[student.id]?.[criterion.id])
            .filter((value): value is number => typeof value === "number");
          return { student, average: given.length === 0 ? null : given.reduce((a, b) => a + b, 0) / given.length };
        }),
      })),
      official: project.state === "GRADED" || project.state === "CLOSED",
    };
  }

  async downloadPdf(actor: Actor, projectId: number): Promise<DownloadedFile> {
    const minutes = await this.getMinutes(actor, projectId);
    const text = `%PDF-1.4\n% Demo minutes for ${minutes.projectTitle}\n%%EOF\n`;
    return { blob: new Blob([text], { type: "application/pdf" }), fileName: `minutes-${projectId}.pdf` };
  }

  async closeProject(actor: Actor, projectId: number): Promise<MinutesDocument> {
    requireProfessor(actor);
    if (!actor.admin && !this.defences.juryOf(projectId).includes(actor.userId)) {
      throw new ForbiddenError("Only the jury or an administrator can close the project");
    }
    this.projects.applyTransition(actor, projectId, "CLOSED", "Closed project");
    return this.getMinutes(actor, projectId);
  }
}
