import { requireProfessor } from "@/services/common/access";
import { ConflictError, ForbiddenError } from "@/services/common/service-errors";
import type { MockDefenceService } from "@/services/defence/mock-defence-service";
import type { EditionService } from "@/services/edition/edition-service";
import type { MockGradingService } from "@/services/grading/mock-grading-service";
import type { MinutesService } from "@/services/minutes/minutes-service";
import type { MockProjectService } from "@/services/project/mock-project-service";
import type { Actor } from "@/types/common/common-types";
import type { MinutesDocument } from "@/types/minutes/minutes-types";

const MINUTES_STATES = ["DEFENDED", "GRADED", "CLOSED"];

export class MockMinutesService implements MinutesService {
  constructor(
    private readonly projects: MockProjectService,
    private readonly defences: MockDefenceService,
    private readonly grading: MockGradingService,
    private readonly editions: EditionService,
  ) {}

  async getMinutes(actor: Actor, projectId: number): Promise<MinutesDocument> {
    requireProfessor(actor);
    const project = this.projects.peek(projectId);
    const defence = this.defences.defenceOf(projectId);
    const session = this.defences.sessionFor(projectId);
    if (!MINUTES_STATES.includes(project.state) || !defence || !session) {
      throw new ConflictError("The minutes are available after the defence session");
    }

    const sheet = await this.grading.getSheet(actor, projectId);
    const settings = await this.editions.getSettings(project.editionId);
    return {
      projectId,
      projectState: project.state,
      projectTitle: project.theme,
      course: settings.edition.course.name,
      academicYear: settings.edition.academicYear,
      startsAt: defence.startsAt,
      room: defence.room,
      supervisor: project.supervisor,
      jury: defence.jury,
      attendance: session.attendance,
      times: session.times,
      behaviour: session.behaviour,
      finals: this.grading.finalsFor(sheet),
      scaleMax: settings.scale.max,
      official: project.state === "GRADED" || project.state === "CLOSED",
    };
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
