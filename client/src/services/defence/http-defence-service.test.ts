import { describe, expect, it } from "vitest";
import { ConflictError, ValidationError } from "@/services/common/service-errors";
import { HttpDefenceService } from "@/services/defence/http-defence-service";
import { dtoWorkflow as w, fakeApi } from "@/test-utils/fake-api";
import type { Actor } from "@/types/common/common-types";

const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false };
const input = { projectId: 7, date: "2027-06-15", time: "09:00", room: " Room C1 ", durationMin: 45, juryIds: [3, 4, 1] };

describe("HttpDefenceService", () => {
  it("answers null when the project has no defence yet (204)", async () => {
    const api = fakeApi({ "GET /api/projects/7/defence": () => ({ status: 204 }) });

    expect(await new HttpDefenceService(api.client).getDefence(carlos, 7)).toBeNull();
  });

  it("returns the defence when there is one", async () => {
    const api = fakeApi({ "GET /api/projects/7/defence": () => ({ body: w.defence }) });

    expect(await new HttpDefenceService(api.client).getDefence(carlos, 7)).toEqual(w.defence);
  });

  it("lists all defences and the ones where the caller is on the jury", async () => {
    const api = fakeApi({
      "GET /api/defences": () => ({ body: [{ defence: w.defence, project: w.project }] }),
      "GET /api/defences/jury": () => ({ body: [] }),
    });
    const service = new HttpDefenceService(api.client);

    expect((await service.listDefences(carlos))[0].defence.room).toBe("Room C1");
    expect(await service.listJuriesOf(carlos)).toEqual([]);
  });

  it("schedules with a PUT of date, time, room, duration and the three jury ids", async () => {
    const api = fakeApi({ "PUT /api/projects/7/defence": () => ({ body: w.defence }) });

    await new HttpDefenceService(api.client).schedule(carlos, input);

    expect(api.last().json).toEqual({ date: "2027-06-15", time: "09:00", room: "Room C1", durationMin: 45, juryIds: [3, 4, 1] });
  });

  it("maps JURY_DOUBLE_BOOKED to a conflict and juryIds errors to the jury field", async () => {
    const booked = fakeApi({ "PUT /api/projects/7/defence": () => ({ status: 409, body: { status: 409, code: "JURY_DOUBLE_BOOKED", message: "Rui Alves has another defence", fieldErrors: [] } }) });
    const invalid = fakeApi({
      "PUT /api/projects/7/defence": () => ({ status: 400, body: { status: 400, code: "VALIDATION_FAILED", message: "Validation failed", fieldErrors: [{ field: "juryIds", message: "Choose 3 distinct professors" }] } }),
    });

    expect(((await new HttpDefenceService(booked.client).schedule(carlos, input).catch((e: unknown) => e)) as ConflictError).code).toBe("JURY_DOUBLE_BOOKED");
    const failure = (await new HttpDefenceService(invalid.client).schedule(carlos, input).catch((e: unknown) => e)) as ValidationError;
    expect(failure.fieldErrors).toEqual({ jury: "Choose 3 distinct professors" });
  });

  it("reads the session and sends ids instead of people when saving and closing", async () => {
    const api = fakeApi({
      "GET /api/projects/7/session": () => ({ body: w.session }),
      "PUT /api/projects/7/session": () => ({ body: w.session }),
      "POST /api/projects/7/session/close": () => ({ body: { ...w.session, closed: true } }),
    });
    const service = new HttpDefenceService(api.client);

    const session = await service.getSession(carlos, 7);
    await service.saveSession(carlos, session);
    const expected = {
      attendance: [{ personId: 11, role: "STUDENT", present: true }, { personId: 3, role: "JURY", present: true }],
      times: [{ party: "Group", plannedMin: 20, usedMin: 18 }],
      behaviour: [{ studentId: 11, note: "Clear and calm." }],
    };
    expect(api.last().json).toEqual(expected);
    expect((await service.closeSession(carlos, session)).closed).toBe(true);
    expect(api.last().json).toEqual(expected);
  });
});
