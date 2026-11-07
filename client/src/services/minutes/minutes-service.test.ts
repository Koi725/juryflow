import { beforeEach, describe, expect, it } from "vitest";
import { createMockServices as createServices, type Services } from "@/services";
import { ConflictError, ForbiddenError } from "@/services/common/service-errors";
import type { Actor } from "@/types/common/common-types";

const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false };
const marta: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const rui: Actor = { userId: 3, role: "PROFESSOR", admin: false };

const scores = { 25: { 1: 15, 2: 15, 3: 15, 4: 15 }, 26: { 1: 14, 2: 14, 3: 14, 4: 14 } };

describe("MockMinutesService (full workflow)", () => {
  let services: Services;
  beforeEach(() => {
    services = createServices();
  });

  it("is not available before the defence session is closed", async () => {
    await expect(services.minutes.getMinutes(carlos, 6)).rejects.toBeInstanceOf(ConflictError);
  });

  it("returns a draft with provisional grades while jury members are missing", async () => {
    const minutes = await services.minutes.getMinutes(marta, 7);

    expect(minutes.official).toBe(false);
    expect(minutes.jury.map((j) => j.fullName)).toEqual(["Marta Costa", "Carlos Mendes", "Rui Alves"]);
    expect(minutes.finals).toHaveLength(2);
    expect(minutes.times[0].party).toBe("Paulo Reis");
  });

  it("becomes official after the last jury member grades, and the project can then be closed", async () => {
    await services.grading.submitScores(carlos, 7, scores);

    const minutes = await services.minutes.getMinutes(carlos, 7);
    expect(minutes.official).toBe(true);
    expect(minutes.projectState).toBe("GRADED");
    expect(minutes.finals[0].finalGrade).not.toBeNull();

    await expect(services.minutes.closeProject(rui, 7)).resolves.toMatchObject({ projectState: "CLOSED" });
    await expect(services.minutes.closeProject(marta, 7)).rejects.toBeInstanceOf(ConflictError);
  });

  it("cannot close a project that is not graded, or by an outsider", async () => {
    await expect(services.minutes.closeProject(rui, 7)).rejects.toBeInstanceOf(ConflictError);
    await expect(services.minutes.closeProject({ ...rui, userId: 4 }, 7)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("runs the whole workflow from proposal to closed project with a full history", async () => {
    const bruno: Actor = { userId: 12, role: "STUDENT", admin: false };
    const created = await services.projects.createProposal(bruno, {
      editionId: 2,
      theme: "Smart irrigation controller",
      summary: "A controller that waters the campus gardens using soil sensors and the weather forecast.",
      memberIds: [12, 27],
    });
    await services.projects.startEvaluation(carlos, created.id);
    await services.projects.decideProposal(marta, created.id, { decision: "APPROVE", comment: "", supervisorId: 3 });
    await services.deliverables.submit(bruno, { projectId: created.id, milestoneId: 3, file: new File(["demo"], "final.zip"), notes: "" });
    await services.defences.schedule(rui, { projectId: created.id, date: "2027-06-24", time: "09:00", room: "Room C1", durationMin: 45, juryIds: [1, 2, 4] });
    const session = await services.defences.getSession(carlos, created.id);
    await services.defences.closeSession(carlos, { ...session, times: session.times.map((t) => ({ ...t, usedMin: 8 })) });

    const grades = Object.fromEntries([12, 27].map((id) => [id, { 1: 14, 2: 14, 3: 14, 4: 14 }]));
    for (const professor of [marta, carlos, { userId: 4, role: "PROFESSOR" as const, admin: false }]) {
      await services.grading.submitScores(professor, created.id, grades);
    }
    await services.minutes.closeProject(marta, created.id);

    const history = await services.projects.listEvents(marta, created.id);
    expect(history.map((e) => e.toState).filter(Boolean).reverse()).toEqual([
      "PROPOSED", "UNDER_EVALUATION", "APPROVED", "SUPERVISOR_ASSIGNED", "IN_PROGRESS", "FINAL_SUBMITTED",
      "DEFENCE_SCHEDULED", "DEFENDED", "GRADED", "CLOSED",
    ]);
    expect((await services.projects.getProject(marta, created.id)).state).toBe("CLOSED");
  });

  it("describes the students and the per-criterion averages, as the server does", async () => {
    await services.grading.submitScores(carlos, 7, scores);

    const minutes = await services.minutes.getMinutes(carlos, 7);

    expect(minutes.scaleMax).toBe(20);
    expect(minutes.durationMin).toBeGreaterThan(0);
    expect(minutes.students.map((s) => s.fullName)).toEqual(["Paulo Reis", "Rita Sousa"]);
    expect(minutes.criteria).toHaveLength(4);
    expect(minutes.criteria[0].averages[0].student.id).toBe(25);
  });

  it("downloads the minutes as a PDF", async () => {
    const file = await services.minutes.downloadPdf(marta, 7);

    expect(file.fileName).toBe("minutes-7.pdf");
    expect(file.blob.type).toBe("application/pdf");
    expect(await file.blob.text()).toMatch(/^%PDF/);
  });

  it("refuses the PDF before the defence", async () => {
    await expect(services.minutes.downloadPdf(carlos, 6)).rejects.toMatchObject({ code: "MINUTES_NOT_AVAILABLE" });
  });
});
