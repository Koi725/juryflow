import { describe, expect, it } from "vitest";
import { ConflictError } from "@/services/common/service-errors";
import { HttpMinutesService } from "@/services/minutes/http-minutes-service";
import { dtoWorkflow as w, fakeApi } from "@/test-utils/fake-api";
import type { Actor } from "@/types/common/common-types";

const rui: Actor = { userId: 3, role: "PROFESSOR", admin: false };

describe("HttpMinutesService", () => {
  it("reads the minutes with the students and the per-criterion averages", async () => {
    const api = fakeApi({ "GET /api/projects/7/minutes": () => ({ body: w.minutes }) });

    const minutes = await new HttpMinutesService(api.client).getMinutes(rui, 7);

    expect(minutes).toMatchObject({ official: true, scaleMax: 20, durationMin: 45 });
    expect(minutes.students[0].studentNumber).toBe("000001");
    expect(minutes.criteria[0].averages[0].average).toBe(15.33);
  });

  it("reports minutes that are not available yet", async () => {
    const api = fakeApi({ "GET /api/projects/7/minutes": () => ({ status: 409, body: { status: 409, code: "MINUTES_NOT_AVAILABLE", message: "Not yet", fieldErrors: [] } }) });

    const failure = (await new HttpMinutesService(api.client).getMinutes(rui, 7).catch((e: unknown) => e)) as ConflictError;

    expect(failure.code).toBe("MINUTES_NOT_AVAILABLE");
  });

  it("downloads minutes.pdf as a file", async () => {
    const api = fakeApi({
      "GET /api/projects/7/minutes.pdf": () => ({ raw: { content: "%PDF-1.4 minutes", contentType: "application/pdf" }, headers: { "Content-Disposition": "attachment; filename=\"minutes-7.pdf\"" } }),
    });

    const file = await new HttpMinutesService(api.client).downloadPdf(rui, 7);

    expect(file.fileName).toBe("minutes-7.pdf");
    expect(file.blob.type).toBe("application/pdf");
    expect(await file.blob.text()).toBe("%PDF-1.4 minutes");
  });

  it("closes the project and returns the minutes", async () => {
    const api = fakeApi({ "POST /api/projects/7/close": () => ({ body: { ...w.minutes, projectState: "CLOSED" } }) });

    expect((await new HttpMinutesService(api.client).closeProject(rui, 7)).projectState).toBe("CLOSED");
  });
});
