import { describe, expect, it } from "vitest";
import { ConflictError } from "@/services/common/service-errors";
import { HttpGradingService } from "@/services/grading/http-grading-service";
import { dtoWorkflow as w, fakeApi } from "@/test-utils/fake-api";
import type { Actor } from "@/types/common/common-types";

const rui: Actor = { userId: 3, role: "PROFESSOR", admin: false };

describe("HttpGradingService", () => {
  it("reads the sheet with the fixed 0-20 scale and hidden sheets as null", async () => {
    const api = fakeApi({ "GET /api/projects/7/grading": () => ({ body: w.sheet }) });

    const sheet = await new HttpGradingService(api.client).getSheet(rui, 7);

    expect(sheet.scale).toEqual({ min: 0, max: 20 });
    expect(sheet.members[0].scores?.[11]?.[8]).toBe(15);
    expect(sheet.members[1]).toMatchObject({ submitted: true, scores: null });
  });

  it("wraps the matrix as {scores} when saving and submitting, keeping empty cells as null", async () => {
    const api = fakeApi({
      "PUT /api/projects/7/grading/scores": () => ({ body: w.sheet }),
      "POST /api/projects/7/grading/submit": () => ({ body: w.sheet }),
    });
    const service = new HttpGradingService(api.client);
    const scores = { 11: { 8: 15, 9: null }, 12: { 8: 12.5, 9: 10 } };

    await service.saveScores(rui, 7, scores);
    expect(api.last().method).toBe("PUT");
    expect(api.last().json).toEqual({ scores });
    await service.submitScores(rui, 7, scores);
    expect(api.last().method).toBe("POST");
    expect(api.last().json).toEqual({ scores });
  });

  it("keeps the cell key of field errors and maps GRADING_NOT_OPEN to a conflict", async () => {
    const api = fakeApi({
      "PUT /api/projects/7/grading/scores": () => ({ status: 400, body: { status: 400, code: "VALIDATION_FAILED", message: "Validation failed", fieldErrors: [{ field: "11-8", message: "must be between 0 and 20" }] } }),
      "POST /api/projects/7/grading/submit": () => ({ status: 409, body: { status: 409, code: "GRADING_NOT_OPEN", message: "Not open", fieldErrors: [] } }),
    });
    const service = new HttpGradingService(api.client);

    expect(((await service.saveScores(rui, 7, { 11: { 8: 99 } }).catch((e: unknown) => e)) as { fieldErrors: unknown }).fieldErrors).toEqual({ "11-8": "must be between 0 and 20" });
    expect(((await service.submitScores(rui, 7, {}).catch((e: unknown) => e)) as ConflictError).code).toBe("GRADING_NOT_OPEN");
  });

  it("reads final grades with member grades in jury order", async () => {
    const api = fakeApi({ "GET /api/projects/7/grades": () => ({ body: w.grades }) });

    const grades = await new HttpGradingService(api.client).getFinalGrades(rui, 7);

    expect(grades[0]).toMatchObject({ memberGrades: [15.5, null, 14], finalGrade: 14.75 });
    expect(grades[1].finalGrade).toBeNull();
  });
});
