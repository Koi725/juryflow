import { describe, expect, it } from "vitest";
import { ConflictError, NotFoundError, ValidationError } from "@/services/common/service-errors";
import { HttpEditionService, mapCriteriaFieldErrors } from "@/services/edition/http-edition-service";
import { dto, fakeApi } from "@/test-utils/fake-api";
import type { Actor } from "@/types/common/common-types";

const admin: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const course = { id: 1, code: "PROJ", name: "Project course" };
const lab = { id: 2, code: "LAB", name: "Laboratory project" };
const criteria = { criteria: [dto.criterion, dto.criterion2], totalWeight: 100.5, complete: false };
const error = (status: number, message: string, fieldErrors: { field: string; message: string }[] = [], code = "CONFLICT") => ({ status, body: { status, code, message, fieldErrors } });

const settingsRoutes = {
  "GET /api/editions/2": () => ({ body: dto.edition2027 }),
  "GET /api/editions/2/milestones": () => ({ body: [dto.milestone] }),
  "GET /api/editions/2/criteria": () => ({ body: criteria }),
};

describe("HttpEditionService", () => {
  it("does not claim features the API lacks", () => {
    const service = new HttpEditionService(fakeApi({}).client);

    expect(service.capabilities).toEqual({ milestoneType: true });
  });

  it("lists courses and creates or renames one", async () => {
    const api = fakeApi({
      "GET /api/courses": () => ({ body: [course, lab] }),
      "POST /api/courses": () => ({ status: 201, body: course }),
      "PUT /api/courses/1": () => ({ body: { ...course, name: "Renamed" } }),
    });
    const service = new HttpEditionService(api.client);

    expect(await service.listCourses()).toEqual([course, lab]);
    expect(await service.createCourse(admin, { code: " PROJ ", name: " Project course " })).toEqual(course);
    expect(api.last().json).toEqual({ code: "PROJ", name: "Project course" });
    expect((await service.updateCourse(admin, 1, { code: "PROJ", name: "Renamed" })).name).toBe("Renamed");
  });

  it("lists the caller's own editions for any role, newest first", async () => {
    const api = fakeApi({ "GET /api/editions/mine": () => ({ body: [dto.edition2026, dto.labEdition, dto.edition2027] }) });
    const service = new HttpEditionService(api.client);

    expect((await service.listMyEditions()).map((e) => `${e.academicYear} ${e.courseCode}`)).toEqual(["2026/2027 LAB", "2026/2027 PROJ", "2025/2026 PROJ"]);
    expect((await service.getActiveEdition()).courseCode).toBe("LAB");
    expect(api.calls.every((c) => c.path === "/api/editions/mine")).toBe(true);
  });

  it("flattens the editions of every course, newest year first and by course code", async () => {
    const api = fakeApi({
      "GET /api/courses": () => ({ body: [course, lab] }),
      "GET /api/courses/1/editions": () => ({ body: [dto.edition2027, dto.edition2026] }),
      "GET /api/courses/2/editions": () => ({ body: [dto.labEdition] }),
    });
    const service = new HttpEditionService(api.client);

    expect((await service.listEditions()).map((e) => `${e.academicYear} ${e.courseCode}`)).toEqual(["2026/2027 LAB", "2026/2027 PROJ", "2025/2026 PROJ"]);
  });

  it("has no active edition when the caller is not enrolled anywhere", async () => {
    const service = new HttpEditionService(fakeApi({ "GET /api/editions/mine": () => ({ body: [] }) }).client);

    await expect(service.getActiveEdition()).rejects.toBeInstanceOf(NotFoundError);
  });

  it("creates an edition under its course", async () => {
    const api = fakeApi({ "POST /api/courses/1/editions": () => ({ status: 201, body: dto.edition2027 }) });

    const edition = await new HttpEditionService(api.client).createEdition(admin, { courseId: 1, academicYear: " 2026/2027 " });

    expect(edition).toEqual(dto.edition2027);
    expect(api.last().json).toEqual({ academicYear: "2026/2027" });
  });

  it("assembles the settings from the edition, milestones and criteria", async () => {
    const service = new HttpEditionService(fakeApi(settingsRoutes).client);

    const settings = await service.getSettings(2);

    expect(settings.edition).toEqual(dto.edition2027);
    expect(settings.milestones).toEqual([dto.milestone]);
    expect(settings.criteria).toEqual([dto.criterion, dto.criterion2]);
    expect(settings).toMatchObject({ totalWeight: 100.5, complete: false, locked: false, scale: { min: 0, max: 20 }, formula: "WEIGHTED_AVERAGE_THEN_MEAN" });
  });

  it("falls back to a 0-20 scale while there are no criteria", async () => {
    const service = new HttpEditionService(
      fakeApi({ ...settingsRoutes, "GET /api/editions/2/criteria": () => ({ body: { criteria: [], totalWeight: 0, complete: false } }) }).client,
    );

    expect((await service.getSettings(2)).scale).toEqual({ min: 0, max: 20 });
  });

  it("creates a milestone with POST and updates one with PUT, sending an ISO deadline", async () => {
    const api = fakeApi({
      ...settingsRoutes,
      "POST /api/editions/2/milestones": () => ({ status: 201, body: dto.milestone }),
      "PUT /api/editions/2/milestones/5": () => ({ body: dto.milestone }),
    });
    const service = new HttpEditionService(api.client);

    await service.saveMilestone(admin, 2, { name: " Milestone 1 ", description: "", type: "INTERMEDIATE", deadline: "2027-03-01T23:59:00Z" });
    const create = api.calls.find((c) => c.method === "POST")!;
    expect(create.json).toEqual({ name: "Milestone 1", description: null, deadline: "2027-03-01T23:59:00.000Z", type: "INTERMEDIATE" });

    await service.saveMilestone(admin, 2, { id: 5, name: "Milestone 1", description: "First deliverable", type: "INTERMEDIATE", deadline: "2027-03-02T10:00:00Z" });
    const update = api.calls.find((c) => c.method === "PUT")!;
    expect(update.path).toBe("/api/editions/2/milestones/5");
    expect(update.json).toMatchObject({ description: "First deliverable" });
  });

  it("deletes a milestone and returns the fresh settings", async () => {
    const api = fakeApi({ ...settingsRoutes, "DELETE /api/editions/2/milestones/5": () => ({ status: 204 }) });

    const settings = await new HttpEditionService(api.client).deleteMilestone(admin, 2, 5);

    expect(api.calls.map((c) => `${c.method} ${c.path}`)).toContain("DELETE /api/editions/2/milestones/5");
    expect(settings.edition.id).toBe(2);
  });

  it("replaces all criteria in one PUT with positions and the edition scale on each", async () => {
    const api = fakeApi({ ...settingsRoutes, "PUT /api/editions/2/criteria": () => ({ body: criteria }) });

    await new HttpEditionService(api.client).saveCriteria(admin, 2, [{ name: " Report ", weight: 60 }, { name: "Defence", weight: 40 }], { min: 0, max: 10 });

    const put = api.calls.find((c) => c.method === "PUT")!;
    expect(put.json).toEqual({
      criteria: [
        { name: "Report", weight: 60, scaleMin: 0, scaleMax: 10, position: 1 },
        { name: "Defence", weight: 40, scaleMin: 0, scaleMax: 10, position: 2 },
      ],
    });
  });

  it("maps server field paths of the criteria PUT to the editor's keys", async () => {
    const api = fakeApi({
      "PUT /api/editions/2/criteria": () =>
        error(400, "Validation failed", [
          { field: "criteria[1].weight", message: "must be greater than 0" },
          { field: "criteria[0].name", message: "must not be blank" },
          { field: "criteria[0].scaleRangeValid", message: "scaleMin must be lower than scaleMax" },
        ]),
    });

    const failure = await new HttpEditionService(api.client).saveCriteria(admin, 2, [{ name: "", weight: 50 }, { name: "B", weight: 0 }], { min: 0, max: 20 }).catch((e) => e);

    expect(failure).toBeInstanceOf(ValidationError);
    expect(failure.fieldErrors).toEqual({ "weight-1": "must be greater than 0", "name-0": "must not be blank", scale: "scaleMin must be lower than scaleMax" });
  });

  it("passes server conflicts through with their message", async () => {
    const api = fakeApi({ "POST /api/courses": () => error(409, "Course code 'PROJ' already exists") });

    const failure = await new HttpEditionService(api.client).createCourse(admin, { code: "PROJ", name: "Project" }).catch((e) => e);

    expect(failure).toBeInstanceOf(ConflictError);
    expect(failure.message).toBe("Course code 'PROJ' already exists");
  });

  it("reads the criteria lock and keeps it false when the server omits it", async () => {
    const locked = fakeApi({ ...settingsRoutes, "GET /api/editions/2/criteria": () => ({ body: { ...criteria, locked: true } }) });
    const open = fakeApi({ ...settingsRoutes, "GET /api/editions/2/criteria": () => ({ body: { ...criteria, locked: false } }) });

    expect((await new HttpEditionService(locked.client).getSettings(2)).locked).toBe(true);
    expect((await new HttpEditionService(open.client).getSettings(2)).locked).toBe(false);
  });

  it("reports CRITERIA_LOCKED as a conflict with its code", async () => {
    const api = fakeApi({ "PUT /api/editions/2/criteria": () => error(409, "A jury sheet was submitted", [], "CRITERIA_LOCKED") });

    const failure = (await new HttpEditionService(api.client).saveCriteria(admin, 2, [{ name: "Only", weight: 100 }], { min: 0, max: 20 }).catch((e: unknown) => e)) as ConflictError;

    expect(failure).toBeInstanceOf(ConflictError);
    expect(failure.code).toBe("CRITERIA_LOCKED");
  });

  it("reads the edition comparison of a course exactly as the server sends it", async () => {
    const body = [
      {
        editionId: 2, academicYear: "2026/2027", students: 24,
        projects: { total: 7, byState: { CLOSED: 3, IN_PROGRESS: 4 } },
        approvalRate: 0.857, averageDaysToApproval: 4.5, averageFinalGrade: 15.2,
        gradeDistribution: [{ label: "0\u20139.4", count: 0 }, { label: "9.5\u201313.4", count: 1 }, { label: "13.5\u201316.4", count: 2 }, { label: "16.5\u201320", count: 0 }],
      },
      { editionId: 1, academicYear: "2025/2026", students: 20, projects: { total: 0, byState: {} }, approvalRate: 0, averageDaysToApproval: null, averageFinalGrade: null, gradeDistribution: [] },
    ];
    const api = fakeApi({ "GET /api/courses/1/editions/comparison": () => ({ body }) });

    const rows = await new HttpEditionService(api.client).compareEditions(1);

    expect(rows).toEqual(body);
    expect(rows[1].averageDaysToApproval).toBeNull();
  });

  it("reports a comparison the caller or the course does not allow", async () => {
    const api = fakeApi({ "GET /api/courses/9/editions/comparison": () => error(404, "Course not found", [], "NOT_FOUND") });

    await expect(new HttpEditionService(api.client).compareEditions(9)).rejects.toBeInstanceOf(NotFoundError);
  });

  it("maps field paths", () => {
    expect(mapCriteriaFieldErrors({ criteria: "must not be empty", "criteria[3].name": "x", other: "y" })).toEqual({ criteria: "must not be empty", "name-3": "x", other: "y" });
  });

  it("changes the academic year with a PUT", async () => {
    const api = fakeApi({ "PUT /api/editions/2": () => ({ body: { ...dto.edition2027, academicYear: "2027/2028" } }) });

    const edition = await new HttpEditionService(api.client).updateEdition(admin, 2, " 2027/2028 ");

    expect(edition.academicYear).toBe("2027/2028");
    expect(api.last().json).toEqual({ academicYear: "2027/2028" });
  });

  it("deletes an edition, and keeps the code when it is not empty", async () => {
    const ok = fakeApi({ "DELETE /api/editions/3": () => ({ status: 204 }) });
    const busy = fakeApi({ "DELETE /api/editions/2": () => error(409, "The edition has enrolments", [], "EDITION_NOT_EMPTY") });

    await expect(new HttpEditionService(ok.client).deleteEdition(admin, 3)).resolves.toBeUndefined();
    expect(ok.last().method).toBe("DELETE");
    const failure = (await new HttpEditionService(busy.client).deleteEdition(admin, 2).catch((e: unknown) => e)) as ConflictError;
    expect(failure.code).toBe("EDITION_NOT_EMPTY");
  });
});
