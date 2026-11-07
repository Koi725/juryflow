import { requireProfessor } from "@/services/common/access";
import type { Clock } from "@/services/common/clock";
import type { MockUserStore } from "@/services/common/mock-user-store";
import { ConflictError, ForbiddenError, NotFoundError, ValidationError } from "@/services/common/service-errors";
import type { DefenceService, DefenceWithProject } from "@/services/defence/defence-service";
import { overlaps, toInstant, validateClosing, validateSchedule, validateSession } from "@/services/defence/defence-validation";
import type { MockProjectService } from "@/services/project/mock-project-service";
import type { Actor } from "@/types/common/common-types";
import type { Defence, DefenceRecord, ScheduleDefenceInput, SessionDraft, SessionRecord } from "@/types/defence/defence-types";

const SESSION_STATES = ["DEFENCE_SCHEDULED", "DEFENDED", "GRADED", "CLOSED"];

export class MockDefenceService implements DefenceService {
  private defences: DefenceRecord[];
  private sessions: SessionDraft[];

  constructor(
    seedDefences: DefenceRecord[],
    seedSessions: SessionDraft[],
    private readonly projects: MockProjectService,
    private readonly users: MockUserStore,
    private readonly clock: Clock,
  ) {
    this.defences = seedDefences.map((d) => ({ ...d, juryIds: [...d.juryIds] }));
    this.sessions = seedSessions.map((s) => ({
      ...s,
      attendance: s.attendance.map((a) => ({ ...a })),
      times: s.times.map((t) => ({ ...t })),
      behaviour: s.behaviour.map((b) => ({ ...b })),
    }));
  }

  async getDefence(actor: Actor, projectId: number): Promise<Defence | null> {
    requireProfessor(actor);
    const record = this.defences.find((d) => d.projectId === projectId);
    return record ? this.toDefence(record) : null;
  }

  async listDefences(actor: Actor): Promise<DefenceWithProject[]> {
    requireProfessor(actor);
    return this.defences
      .map((d) => ({ defence: this.toDefence(d), project: this.projects.peek(d.projectId) }))
      .sort((a, b) => a.defence.startsAt.localeCompare(b.defence.startsAt));
  }

  async listJuriesOf(actor: Actor): Promise<DefenceWithProject[]> {
    return (await this.listDefences(actor)).filter((item) => item.defence.jury.some((m) => m.id === actor.userId));
  }

  async schedule(actor: Actor, input: ScheduleDefenceInput): Promise<Defence> {
    requireProfessor(actor);
    const project = this.projects.peek(input.projectId);
    if (!actor.admin && project.supervisor?.id !== actor.userId) {
      throw new ForbiddenError("Only the supervisor or an administrator can schedule the defence");
    }
    if (project.state !== "FINAL_SUBMITTED" && project.state !== "DEFENCE_SCHEDULED") {
      throw new ConflictError("A defence can be scheduled after the final submission", "NOT_SCHEDULABLE");
    }
    if (this.sessionOf(project.id)?.closed) throw new ConflictError("The session was already closed", "SESSION_CLOSED");

    const errors = validateSchedule(input, this.clock.now());
    const professorsOk = input.juryIds.every((id) => this.users.find(id)?.role === "PROFESSOR");
    if (!errors.jury && !professorsOk) errors.jury = "Jury members must be professors";
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    const startsAt = toInstant(input.date, input.time)!;
    const clash = this.defences.find(
      (d) =>
        d.projectId !== project.id &&
        overlaps(startsAt, input.durationMin, d.startsAt, d.durationMin) &&
        d.juryIds.some((id) => input.juryIds.includes(id)),
    );
    if (clash) {
      const member = clash.juryIds.find((id) => input.juryIds.includes(id))!;
      throw new ValidationError({ jury: `${this.users.personRef(member).fullName} already sits on another jury at that time` });
    }

    const record: DefenceRecord = {
      projectId: project.id,
      startsAt,
      room: input.room.trim(),
      durationMin: input.durationMin,
      juryIds: [...input.juryIds],
    };
    const rescheduling = project.state === "DEFENCE_SCHEDULED";
    this.defences = [...this.defences.filter((d) => d.projectId !== project.id), record];

    if (rescheduling) this.projects.recordAction(actor.userId, project.id, "Rescheduled defence");
    else this.projects.applyTransition(actor, project.id, "DEFENCE_SCHEDULED", "Scheduled defence");
    return this.toDefence(record);
  }

  async getSession(actor: Actor, projectId: number): Promise<SessionRecord> {
    requireProfessor(actor);
    const project = this.projects.peek(projectId);
    const defence = this.defences.find((d) => d.projectId === projectId);
    if (!defence || !SESSION_STATES.includes(project.state)) throw new ConflictError("The defence is not scheduled yet", "DEFENCE_NOT_SCHEDULED");
    const isJury = defence.juryIds.includes(actor.userId);
    if (!isJury && !actor.admin && project.supervisor?.id !== actor.userId) {
      throw new ForbiddenError("Only the jury, the supervisor or an administrator can see the session");
    }
    return this.toSession(this.sessionOf(projectId) ?? this.defaultSession(defence));
  }

  async saveSession(actor: Actor, record: SessionRecord): Promise<SessionRecord> {
    const defence = this.juryDefence(actor, record.projectId);
    this.assertOpen(record.projectId);
    const errors = validateSession(record);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);
    return this.toSession(this.store(defence, record, false));
  }

  async closeSession(actor: Actor, record: SessionRecord): Promise<SessionRecord> {
    const defence = this.juryDefence(actor, record.projectId);
    this.assertOpen(record.projectId);
    const errors = validateClosing(record);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    const stored = this.store(defence, record, true);
    this.projects.applyTransition(actor, record.projectId, "DEFENDED", "Closed defence session");
    return this.toSession(stored);
  }

  // ---- used by the other mock services ----------------------------------------------------

  juryOf(projectId: number): number[] {
    return this.defences.find((d) => d.projectId === projectId)?.juryIds ?? [];
  }

  defenceOf(projectId: number): Defence | null {
    const record = this.defences.find((d) => d.projectId === projectId);
    return record ? this.toDefence(record) : null;
  }

  sessionFor(projectId: number): SessionRecord | null {
    const draft = this.sessionOf(projectId);
    return draft ? this.toSession(draft) : null;
  }

  // ---- internals --------------------------------------------------------------------------

  private juryDefence(actor: Actor, projectId: number): DefenceRecord {
    requireProfessor(actor);
    const defence = this.defences.find((d) => d.projectId === projectId);
    if (!defence) throw new NotFoundError("Defence not found");
    if (!defence.juryIds.includes(actor.userId)) throw new ForbiddenError("Only jury members can record the session");
    return defence;
  }

  private assertOpen(projectId: number): void {
    const project = this.projects.peek(projectId);
    if (project.state !== "DEFENCE_SCHEDULED" || this.sessionOf(projectId)?.closed) {
      throw new ConflictError("The session is not open for changes", "SESSION_CLOSED");
    }
  }

  private store(defence: DefenceRecord, record: SessionRecord, closed: boolean): SessionDraft {
    const draft: SessionDraft = {
      projectId: defence.projectId,
      closed,
      attendance: record.attendance.map((a) => ({ personId: a.person.id, role: a.role, present: a.present })),
      times: record.times.map((t) => ({ ...t })),
      behaviour: record.behaviour.map((b) => ({ studentId: b.student.id, note: b.note.trim() })),
    };
    this.sessions = [...this.sessions.filter((s) => s.projectId !== defence.projectId), draft];
    return draft;
  }

  private sessionOf(projectId: number): SessionDraft | undefined {
    return this.sessions.find((s) => s.projectId === projectId);
  }

  /** Planned minutes: 10 per student, 10 for the deliberation, the rest for the jury questions. */
  private defaultSession(defence: DefenceRecord): SessionDraft {
    const project = this.projects.peek(defence.projectId);
    const students = project.members;
    const questions = Math.max(defence.durationMin - 10 * students.length - 10, 5);
    return {
      projectId: defence.projectId,
      closed: false,
      attendance: [
        ...students.map((s) => ({ personId: s.id, role: "STUDENT" as const, present: true })),
        ...defence.juryIds.map((id) => ({ personId: id, role: "JURY" as const, present: true })),
        ...(project.supervisor ? [{ personId: project.supervisor.id, role: "SUPERVISOR" as const, present: true }] : []),
      ],
      times: [
        ...students.map((s) => ({ party: s.fullName, plannedMin: 10, usedMin: 0 })),
        { party: "Jury questions", plannedMin: questions, usedMin: 0 },
        { party: "Deliberation", plannedMin: 10, usedMin: 0 },
      ],
      behaviour: students.map((s) => ({ studentId: s.id, note: "" })),
    };
  }

  private toDefence(record: DefenceRecord): Defence {
    return {
      projectId: record.projectId,
      startsAt: record.startsAt,
      room: record.room,
      durationMin: record.durationMin,
      jury: record.juryIds.map((id) => this.users.personRef(id)),
    };
  }

  private toSession(draft: SessionDraft): SessionRecord {
    return {
      projectId: draft.projectId,
      closed: draft.closed,
      attendance: draft.attendance.map((a) => ({ person: this.users.personRef(a.personId), role: a.role, present: a.present })),
      times: draft.times.map((t) => ({ ...t })),
      behaviour: draft.behaviour.map((b) => ({ student: this.users.personRef(b.studentId), note: b.note })),
    };
  }
}
