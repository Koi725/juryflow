import { beforeEach, describe, expect, it } from "vitest";
import { FixedClock } from "@/services/common/clock";
import { MockUserStore } from "@/services/common/mock-user-store";
import { ConflictError, ForbiddenError, ValidationError } from "@/services/common/service-errors";
import { MockDefenceService } from "@/services/defence/mock-defence-service";
import { overlaps, toInstant, validateClosing, validateSchedule } from "@/services/defence/defence-validation";
import { MockProjectService } from "@/services/project/mock-project-service";
import { DEMO_NOW } from "@/data/common/common-data";
import { defenceSeed, sessionSeed } from "@/data/defence/defence-data";
import { ACTIVE_EDITION_ID } from "@/data/edition/edition-data";
import { eventSeed, projectSeed } from "@/data/project/project-data";
import { userSeed } from "@/data/user/user-data";
import type { Actor } from "@/types/common/common-types";
import type { ScheduleDefenceInput, SessionRecord } from "@/types/defence/defence-types";

const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false }; // supervisor of project 5, jury of 6 and 7
const rui: Actor = { userId: 3, role: "PROFESSOR", admin: false };
const marta: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const sofia: Actor = { userId: 4, role: "PROFESSOR", admin: false };
const ana: Actor = { userId: 11, role: "STUDENT", admin: false };

const schedule: ScheduleDefenceInput = {
  projectId: 5,
  date: "2027-06-19",
  time: "10:00",
  room: "Room A1.02",
  durationMin: 45,
  juryIds: [1, 3, 4],
};

describe("schedule validation", () => {
  const now = new Date(DEMO_NOW);

  it("accepts a complete future schedule", () => {
    expect(validateSchedule(schedule, now)).toEqual({});
  });

  it("rejects past dates, bad durations and incomplete or repeated juries", () => {
    expect(validateSchedule({ ...schedule, date: "2027-05-01" }, now).date).toMatch(/future/);
    expect(validateSchedule({ ...schedule, durationMin: 5 }, now).durationMin).toBeDefined();
    expect(validateSchedule({ ...schedule, juryIds: [1, 3] }, now).jury).toMatch(/3 jury/);
    expect(validateSchedule({ ...schedule, juryIds: [1, 1, 3] }, now).jury).toMatch(/only once/);
    expect(validateSchedule({ ...schedule, room: "" }, now).room).toBeDefined();
  });

  it("builds instants and detects overlapping intervals", () => {
    expect(toInstant("2027-06-19", "10:00")).toBe("2027-06-19T10:00:00.000Z");
    expect(toInstant("2027-13-40", "10:00")).toBeNull();
    expect(overlaps("2027-06-19T10:00:00Z", 45, "2027-06-19T10:30:00Z", 45)).toBe(true);
    expect(overlaps("2027-06-19T10:00:00Z", 45, "2027-06-19T10:45:00Z", 45)).toBe(false);
  });
});

describe("MockDefenceService", () => {
  let service: MockDefenceService;
  let projects: MockProjectService;

  beforeEach(() => {
    const clock = new FixedClock(DEMO_NOW);
    const users = new MockUserStore(userSeed);
    projects = new MockProjectService(projectSeed, eventSeed, users, clock, ACTIVE_EDITION_ID);
    service = new MockDefenceService(defenceSeed, sessionSeed, projects, users, clock);
  });

  it("lets the supervisor schedule a defence, moving the project to DEFENCE_SCHEDULED", async () => {
    const defence = await service.schedule(carlos, schedule);

    expect(defence.jury.map((m) => m.id)).toEqual([1, 3, 4]);
    expect(projects.peek(5).state).toBe("DEFENCE_SCHEDULED");
    expect((await projects.listEvents(carlos, 5))[0]).toMatchObject({ action: "Scheduled defence", toState: "DEFENCE_SCHEDULED" });
  });

  it("refuses scheduling by someone who is neither supervisor nor admin, and by students", async () => {
    await expect(service.schedule(rui, schedule)).rejects.toBeInstanceOf(ForbiddenError);
    await expect(service.schedule(ana, schedule)).rejects.toBeInstanceOf(ForbiddenError);
    expect((await service.schedule(marta, schedule)).projectId).toBe(5);
  });

  it("refuses scheduling before the final submission", async () => {
    await expect(service.schedule(marta, { ...schedule, projectId: 1 })).rejects.toBeInstanceOf(ConflictError);
  });

  it("detects a jury member double-booked at the same time", async () => {
    // project 6 is on 2027-06-18 10:00 with jury 1, 2, 4
    const attempt = service.schedule(carlos, { ...schedule, date: "2027-06-18", time: "10:30", juryIds: [1, 3, 4] });

    await expect(attempt).rejects.toBeInstanceOf(ValidationError);
    await expect(attempt).rejects.toMatchObject({ fieldErrors: { jury: expect.stringMatching(/already sits on another jury/) } });
  });

  it("reschedules without a second transition", async () => {
    const moved = await service.schedule(marta, { ...schedule, projectId: 6, date: "2027-06-20", juryIds: [1, 2, 4] });

    expect(moved.startsAt).toBe("2027-06-20T10:00:00.000Z");
    expect(projects.peek(6).state).toBe("DEFENCE_SCHEDULED");
  });

  it("lists the juries a professor belongs to", async () => {
    expect((await service.listJuriesOf(carlos)).map((i) => i.project.id)).toEqual([7, 6]);
    expect(await service.listJuriesOf(rui)).toHaveLength(1);
  });

  it("builds a default session record with planned times", async () => {
    const session = await service.getSession(carlos, 6);

    expect(session.closed).toBe(false);
    expect(session.times.map((t) => t.party)).toEqual(["Nuno Gomes", "Olga Ferreira", "Jury questions", "Deliberation"]);
    expect(session.times.reduce((sum, t) => sum + t.plannedMin, 0)).toBe(45);
  });

  const filled = async (actor: Actor): Promise<SessionRecord> => {
    const session = await service.getSession(actor, 6);
    return { ...session, times: session.times.map((t) => ({ ...t, usedMin: 5 })) };
  };

  it("saves a draft, then closes the session and moves the project to DEFENDED", async () => {
    const saved = await service.saveSession(carlos, await filled(carlos));
    expect(saved.closed).toBe(false);
    expect(projects.peek(6).state).toBe("DEFENCE_SCHEDULED");

    const closed = await service.closeSession(carlos, saved);

    expect(closed.closed).toBe(true);
    expect(projects.peek(6).state).toBe("DEFENDED");
    await expect(service.saveSession(carlos, closed)).rejects.toBeInstanceOf(ConflictError);
  });

  it("only lets jury members write the record", async () => {
    await expect(service.closeSession(rui, await filled(carlos))).rejects.toBeInstanceOf(ForbiddenError);
    await expect(service.saveSession(sofia, await filled(sofia))).resolves.toBeTruthy();
  });

  it("refuses to close without a student or a jury member present, or with invalid times", async () => {
    const base = await filled(carlos);
    const noStudents = { ...base, attendance: base.attendance.map((a) => (a.role === "STUDENT" ? { ...a, present: false } : a)) };
    const noJury = { ...base, attendance: base.attendance.map((a) => (a.role === "JURY" ? { ...a, present: false } : a)) };
    const badTime = { ...base, times: base.times.map((t, i) => (i === 0 ? { ...t, usedMin: -3 } : t)) };

    expect(validateClosing(noStudents).attendance).toMatch(/student/);
    expect(validateClosing(noJury).attendance).toMatch(/jury/);
    await expect(service.closeSession(carlos, badTime)).rejects.toBeInstanceOf(ValidationError);
    expect(projects.peek(6).state).toBe("DEFENCE_SCHEDULED");
  });

  it("keeps a closed session readable", async () => {
    const session = await service.getSession(marta, 7);

    expect(session.closed).toBe(true);
    expect(session.times[0]).toMatchObject({ party: "Paulo Reis", usedMin: 11 });
  });
});
