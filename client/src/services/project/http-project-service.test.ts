import { describe, expect, it } from "vitest";
import { ConflictError, ValidationError } from "@/services/common/service-errors";
import { HttpProjectService } from "@/services/project/http-project-service";
import { dtoPolish, dtoWorkflow as w, fakeApi } from "@/test-utils/fake-api";
import type { Actor } from "@/types/common/common-types";

const ana: Actor = { userId: 11, role: "STUDENT", admin: false };
const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false };
const input = { editionId: 2, theme: " Smart campus occupancy monitor ", summary: " Sensors and a dashboard for study rooms, as agreed. ", memberIds: [11, 12] };

describe("HttpProjectService", () => {
  it("returns the first project that is not rejected as the student's project", async () => {
    const api = fakeApi({ "GET /api/projects/mine": () => ({ body: [w.project, w.rejected] }) });

    expect(await new HttpProjectService(api.client).getMyProject(ana)).toEqual(w.project);
  });

  it("has no project when the only one was rejected, or when there is none", async () => {
    expect(await new HttpProjectService(fakeApi({ "GET /api/projects/mine": () => ({ body: [w.rejected] }) }).client).getMyProject(ana)).toBeNull();
    expect(await new HttpProjectService(fakeApi({ "GET /api/projects/mine": () => ({ body: [] }) }).client).getMyProject(ana)).toBeNull();
  });

  it("keeps the rejected history in listMyProjects", async () => {
    const api = fakeApi({ "GET /api/projects/mine": () => ({ body: [w.project, w.rejected] }) });

    expect((await new HttpProjectService(api.client).listMyProjects(ana)).map((p) => p.state)).toEqual(["PROPOSED", "REJECTED"]);
  });

  it("creates a proposal with the edition and trimmed text", async () => {
    const api = fakeApi({ "POST /api/projects": () => ({ status: 201, body: w.project }) });

    expect(await new HttpProjectService(api.client).createProposal(ana, input)).toEqual(w.project);
    expect(api.last().json).toEqual({ editionId: 2, theme: "Smart campus occupancy monitor", summary: "Sensors and a dashboard for study rooms, as agreed.", memberIds: [11, 12] });
  });

  it("gives validation errors the form's field names", async () => {
    const api = fakeApi({
      "POST /api/projects": () => ({
        status: 400,
        body: { status: 400, code: "VALIDATION_FAILED", message: "Validation failed", fieldErrors: [{ field: "memberIds", message: "A group has 2 to 5 students" }, { field: "theme", message: "size must be between 5 and 120" }] },
      }),
    });

    const failure = await new HttpProjectService(api.client).createProposal(ana, input).catch((e: unknown) => e);

    expect(failure).toBeInstanceOf(ValidationError);
    expect((failure as ValidationError).fieldErrors).toEqual({ members: "A group has 2 to 5 students", theme: "size must be between 5 and 120" });
  });

  it("surfaces ALREADY_IN_PROJECT as a conflict with its code", async () => {
    const api = fakeApi({ "POST /api/projects": () => ({ status: 409, body: { status: 409, code: "ALREADY_IN_PROJECT", message: "Bruno already belongs to a project", fieldErrors: [] } }) });

    const failure = (await new HttpProjectService(api.client).createProposal(ana, input).catch((e: unknown) => e)) as ConflictError;

    expect(failure).toBeInstanceOf(ConflictError);
    expect(failure.code).toBe("ALREADY_IN_PROJECT");
  });

  it("asks for the candidates of one edition", async () => {
    const api = fakeApi({ "GET /api/projects/candidates": () => ({ body: [w.candidate] }) });

    expect(await new HttpProjectService(api.client).listCandidateMembers(ana, 2)).toEqual([w.candidate]);
    expect(api.last().query.get("editionId")).toBe("2");
  });

  it("resubmits after changes were requested", async () => {
    const api = fakeApi({ "PUT /api/projects/7": () => ({ body: w.project }) });

    await new HttpProjectService(api.client).resubmitProposal(ana, 7, input);

    expect(api.last().json).toEqual({ theme: "Smart campus occupancy monitor", summary: "Sensors and a dashboard for study rooms, as agreed.", memberIds: [11, 12] });
  });

  it("lists pending proposals by states", async () => {
    const api = fakeApi({ "GET /api/projects": () => ({ body: [w.project] }) });

    await new HttpProjectService(api.client).listByStates(carlos, ["PROPOSED", "UNDER_EVALUATION"]);

    expect(api.last().query.get("states")).toBe("PROPOSED,UNDER_EVALUATION");
  });

  it("reads the supervised projects with their pending actions", async () => {
    const api = fakeApi({ "GET /api/projects/supervised": () => ({ body: [w.supervisedItem] }) });

    const [item] = await new HttpProjectService(api.client).listSupervised(carlos);

    expect(item).toMatchObject({ awaitingReview: true, needsDefence: true });
    expect(item.project.state).toBe("FINAL_SUBMITTED");
  });

  it("starts the evaluation and decides: approve sends the supervisor, the others only a comment", async () => {
    const api = fakeApi({
      "POST /api/projects/7/evaluation": () => ({ body: { ...w.project, state: "UNDER_EVALUATION" } }),
      "POST /api/projects/7/decision": () => ({ body: w.approved }),
    });
    const service = new HttpProjectService(api.client);

    expect((await service.startEvaluation(carlos, 7)).state).toBe("UNDER_EVALUATION");
    await service.decideProposal(carlos, 7, { decision: "APPROVE", comment: "", supervisorId: 2 });
    expect(api.last().json).toEqual({ decision: "APPROVE", comment: null, supervisorId: 2 });
    await service.decideProposal(carlos, 7, { decision: "REQUEST_CHANGES", comment: " Describe the privacy rules. ", supervisorId: 2 });
    expect(api.last().json).toEqual({ decision: "REQUEST_CHANGES", comment: "Describe the privacy rules.", supervisorId: null });
  });

  it("reads one project and its events", async () => {
    const api = fakeApi({ "GET /api/projects/7": () => ({ body: w.project }), "GET /api/projects/7/events": () => ({ body: [w.event] }) });
    const service = new HttpProjectService(api.client);

    expect((await service.getProject(ana, 7)).theme).toBe("Smart campus occupancy monitor");
    expect((await service.listEvents(ana, 7))[0].action).toBe("Submitted proposal");
  });

  it("reads the student's own final grade, and reports that it is not available yet", async () => {
    const ok = fakeApi({ "GET /api/projects/7/my-grade": () => ({ body: dtoPolish.myGrade }) });
    const early = fakeApi({ "GET /api/projects/7/my-grade": () => ({ status: 409, body: { status: 409, code: "GRADE_NOT_AVAILABLE", message: "Not closed yet", fieldErrors: [] } }) });

    expect(await new HttpProjectService(ok.client).getMyGrade(ana, 7)).toEqual(dtoPolish.myGrade);
    const failure = (await new HttpProjectService(early.client).getMyGrade(ana, 7).catch((e: unknown) => e)) as ConflictError;
    expect(failure).toBeInstanceOf(ConflictError);
    expect(failure.code).toBe("GRADE_NOT_AVAILABLE");
  });

  it("reassigns the supervisor with a PUT and returns the fresh project", async () => {
    const api = fakeApi({
      "PUT /api/projects/7/supervisor": () => ({ status: 204 }),
      "GET /api/projects/7": () => ({ body: { ...w.approved, supervisor: w.sofia } }),
    });

    const project = await new HttpProjectService(api.client).reassignSupervisor(carlos, 7, 4);

    expect(api.calls[0].json).toEqual({ supervisorId: 4 });
    expect(project.supervisor).toEqual(w.sofia);
  });

  it("keeps the code when the supervisor can no longer be changed", async () => {
    const api = fakeApi({ "PUT /api/projects/7/supervisor": () => ({ status: 409, body: { status: 409, code: "SUPERVISOR_CHANGE_NOT_ALLOWED", message: "Defence scheduled", fieldErrors: [] } }) });

    const failure = (await new HttpProjectService(api.client).reassignSupervisor(carlos, 7, 4).catch((e: unknown) => e)) as ConflictError;

    expect(failure.code).toBe("SUPERVISOR_CHANGE_NOT_ALLOWED");
  });
});
