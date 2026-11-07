import { describe, expect, it } from "vitest";
import { ConflictError } from "@/services/common/service-errors";
import { HttpDeliverableService } from "@/services/deliverable/http-deliverable-service";
import { dtoWorkflow as w, fakeApi } from "@/test-utils/fake-api";
import type { Actor } from "@/types/common/common-types";

const ana: Actor = { userId: 11, role: "STUDENT", admin: false };
const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false };

describe("HttpDeliverableService", () => {
  it("lists one row per milestone, with or without a submission", async () => {
    const api = fakeApi({ "GET /api/projects/7/deliverables": () => ({ body: [w.row, w.emptyRow] }) });

    const rows = await new HttpDeliverableService(api.client).listForProject(ana, 7);

    expect(rows[0].submission).toMatchObject({ id: 31, version: 2, sizeBytes: 1536, status: "SUBMITTED" });
    expect(rows[1]).toMatchObject({ submission: null, milestone: { type: "FINAL" } });
  });

  it("uploads the real file as multipart with the milestone and notes", async () => {
    const api = fakeApi({ "POST /api/projects/7/deliverables": () => ({ status: 201, body: w.submission }) });
    const file = new File(["%PDF-1.4 demo"], "milestone-1.pdf", { type: "application/pdf" });

    const result = await new HttpDeliverableService(api.client).submit(ana, { projectId: 7, milestoneId: 5, file, notes: " First version " });

    expect(result.id).toBe(31);
    const form = api.last().form!;
    expect((form.get("file") as File).name).toBe("milestone-1.pdf");
    expect(form.get("milestoneId")).toBe("5");
    expect(form.get("notes")).toBe("First version");
    expect(api.last().headers["Content-Type"]).toBeUndefined(); // the browser adds the multipart boundary
  });

  it("leaves the notes out when there are none", async () => {
    const api = fakeApi({ "POST /api/projects/7/deliverables": () => ({ status: 201, body: w.submission }) });

    await new HttpDeliverableService(api.client).submit(ana, { projectId: 7, milestoneId: 5, file: new File(["x"], "a.zip"), notes: "  " });

    expect(api.last().form!.has("notes")).toBe(false);
  });

  it("maps the deadline and acknowledgement conflicts to their codes", async () => {
    const api = fakeApi({
      "POST /api/projects/7/deliverables": () => ({ status: 409, body: { status: 409, code: "FINAL_DEADLINE_PASSED", message: "The final deadline passed", fieldErrors: [] } }),
    });

    const failure = (await new HttpDeliverableService(api.client).submit(ana, { projectId: 7, milestoneId: 6, file: new File(["x"], "a.zip"), notes: "" }).catch((e: unknown) => e)) as ConflictError;

    expect(failure.code).toBe("FINAL_DEADLINE_PASSED");
  });

  it("downloads a file with the name from Content-Disposition", async () => {
    const api = fakeApi({
      "GET /api/deliverables/31/download": () => ({ raw: { content: "%PDF-1.4 demo", contentType: "application/pdf" }, headers: { "Content-Disposition": 'attachment; filename="milestone-1.pdf"' } }),
    });

    const file = await new HttpDeliverableService(api.client).download(ana, 31);

    expect(file.fileName).toBe("milestone-1.pdf");
    expect(await file.blob.text()).toBe("%PDF-1.4 demo");
    expect(api.last().headers.Accept).toBeUndefined();
  });

  it("reads the review queue and one item", async () => {
    const api = fakeApi({
      "GET /api/deliverables/awaiting-review": () => ({ body: [w.reviewItem] }),
      "GET /api/deliverables/31/review": () => ({ body: w.reviewItem }),
    });
    const service = new HttpDeliverableService(api.client);

    expect((await service.listAwaitingReview(carlos))[0].submission.id).toBe(31);
    expect((await service.getForReview(carlos, 31)).milestone.name).toBe("Milestone 1");
  });

  it("acknowledges and comments, and reports a superseded version", async () => {
    const api = fakeApi({
      "POST /api/deliverables/31/acknowledge": () => ({ body: { ...w.submission, status: "ACKNOWLEDGED" } }),
      "POST /api/deliverables/31/comments": () => ({ status: 409, body: { status: 409, code: "SUPERSEDED", message: "Replaced by a newer version", fieldErrors: [] } }),
    });
    const service = new HttpDeliverableService(api.client);

    expect((await service.acknowledge(carlos, 31)).status).toBe("ACKNOWLEDGED");
    const failure = (await service.comment(carlos, 31, " Please add the data model. ").catch((e: unknown) => e)) as ConflictError;
    expect(api.last().json).toEqual({ text: "Please add the data model." });
    expect(failure.code).toBe("SUPERSEDED");
  });
});
