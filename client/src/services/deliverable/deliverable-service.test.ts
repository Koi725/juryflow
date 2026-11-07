import { beforeEach, describe, expect, it } from "vitest";
import { FixedClock } from "@/services/common/clock";
import { MockUserStore } from "@/services/common/mock-user-store";
import { ConflictError, ForbiddenError, ValidationError } from "@/services/common/service-errors";
import { MockDeliverableService } from "@/services/deliverable/mock-deliverable-service";
import { deliverableStatus, submitBlock } from "@/services/deliverable/deliverable-status";
import { validateComment, validateSubmission } from "@/services/deliverable/deliverable-validation";
import { MockEditionService } from "@/services/edition/mock-edition-service";
import { MockProjectService } from "@/services/project/mock-project-service";
import { DEMO_NOW } from "@/data/common/common-data";
import { submissionSeed } from "@/data/deliverable/deliverable-data";
import { ACTIVE_EDITION_ID, archivedComparisons, courseSeed, criterionSeed, editionSeed, milestoneSeed, scaleSeed } from "@/data/edition/edition-data";
import { eventSeed, projectSeed } from "@/data/project/project-data";
import { userSeed } from "@/data/user/user-data";
import type { Actor } from "@/types/common/common-types";

const ana: Actor = { userId: 11, role: "STUDENT", admin: false };
const ines: Actor = { userId: 19, role: "STUDENT", admin: false };
const kate: Actor = { userId: 21, role: "STUDENT", admin: false };
const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false };
const rui: Actor = { userId: 3, role: "PROFESSOR", admin: false };

const file = { fileName: "report.pdf", fileSizeKb: 1200, notes: "Second milestone" };
/** A real File for the service calls (the validator works from name and size). */
const upload = (name = "report.pdf", notes = "Second milestone") => ({ file: new File(["demo"], name, { type: "application/pdf" }), notes });

describe("submission validation", () => {
  it("accepts pdf and zip files within the size limit", () => {
    expect(validateSubmission(file)).toEqual({});
    expect(validateSubmission({ ...file, fileName: "code.ZIP" })).toEqual({});
  });

  it("rejects missing, wrong-type, empty and oversized files", () => {
    expect(validateSubmission({ ...file, fileName: "" }).file).toMatch(/Choose/);
    expect(validateSubmission({ ...file, fileName: "notes.txt" }).file).toMatch(/Only/);
    expect(validateSubmission({ ...file, fileSizeKb: 0 }).file).toMatch(/empty/);
    expect(validateSubmission({ ...file, fileSizeKb: 30 * 1024 }).file).toMatch(/25 MB/);
  });

  it("limits the notes and the comment length", () => {
    expect(validateSubmission({ ...file, notes: "x".repeat(501) }).notes).toBeDefined();
    expect(validateComment("ok").comment).toBeDefined();
    expect(validateComment("Looks good").comment).toBeUndefined();
  });
});

describe("MockDeliverableService", () => {
  let clock: FixedClock;
  let projects: MockProjectService;
  let service: MockDeliverableService;

  beforeEach(() => {
    clock = new FixedClock(DEMO_NOW);
    const users = new MockUserStore(userSeed);
    projects = new MockProjectService(projectSeed, eventSeed, users, clock, ACTIVE_EDITION_ID);
    const editions = new MockEditionService(
      { courses: courseSeed, editions: editionSeed, milestones: milestoneSeed, criteria: criterionSeed, scales: scaleSeed, activeEditionId: ACTIVE_EDITION_ID, archived: archivedComparisons },
      () => ({ projects: 0, closed: 0, averageFinalGrade: null }),
    );
    service = new MockDeliverableService(submissionSeed, projects, editions, users, clock);
  });

  it("lists one row per milestone with the submission when present", async () => {
    const rows = await service.listForProject(ana, 1);

    expect(rows.map((r) => r.milestone.name)).toEqual(["Milestone 1", "Milestone 2", "Final submission"]);
    expect(rows[0].submission?.status).toBe("ACKNOWLEDGED");
    expect(rows[1].submission).toBeNull();
  });

  it("keeps other groups' projects private", async () => {
    await expect(service.listForProject(ines, 1)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("submits an intermediate deliverable and logs it", async () => {
    const submission = await service.submit(ana, { projectId: 1, milestoneId: 2, ...upload() });

    expect(submission.status).toBe("SUBMITTED");
    expect(submission.late).toBe(false);
    const history = await projects.listEvents(carlos, 1);
    expect(history[0].action).toBe("Submitted Milestone 2");
  });

  it("replaces a deliverable until it is acknowledged", async () => {
    await service.submit(ines, { projectId: 4, milestoneId: 1, ...upload() });
    expect((await service.listForProject(ines, 4))[0].submission?.fileName).toBe("report.pdf");

    await expect(service.submit(ana, { projectId: 1, milestoneId: 1, ...upload() })).rejects.toBeInstanceOf(ConflictError);
  });

  it("moves the project to FINAL_SUBMITTED with a final submission before the deadline", async () => {
    await service.submit(ana, { projectId: 1, milestoneId: 3, ...upload("final.zip", "") });

    expect(projects.peek(1).state).toBe("FINAL_SUBMITTED");
  });

  it("enforces the final deadline", async () => {
    clock.set("2027-06-01T08:00:00Z");

    await expect(service.submit(ana, { projectId: 1, milestoneId: 3, ...upload("final.zip", "") })).rejects.toThrow(/deadline/);
    expect(projects.peek(1).state).toBe("IN_PROGRESS");
  });

  it("flags a late intermediate deliverable but accepts it", async () => {
    clock.set("2027-05-26T08:00:00Z");

    expect((await service.submit(ana, { projectId: 1, milestoneId: 2, ...upload() })).late).toBe(true);
  });

  it("refuses submissions once the project is past the work phase", async () => {
    await expect(service.submit(kate, { projectId: 5, milestoneId: 2, ...upload() })).rejects.toBeInstanceOf(ConflictError);
  });

  it("lets only the supervisor review", async () => {
    const waiting = await service.listAwaitingReview(carlos);

    expect(waiting.map((w) => w.submission.id).sort()).toEqual([2, 3]);
    await expect(service.acknowledge(rui, 2)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("acknowledges and comments, writing history entries", async () => {
    const commented = await service.comment(carlos, 2, "Please add the API errors.");
    expect(commented.comments).toHaveLength(1);

    const acknowledged = await service.acknowledge(carlos, 2);
    expect(acknowledged.status).toBe("ACKNOWLEDGED");
    await expect(service.acknowledge(carlos, 2)).rejects.toBeInstanceOf(ConflictError);

    const actions = (await projects.listEvents(carlos, 4)).map((e) => e.action);
    expect(actions.slice(0, 2)).toEqual(["Acknowledged Milestone 1", "Commented on Milestone 1"]);
  });

  it("rejects a too-short comment", async () => {
    await expect(service.comment(carlos, 2, "ok")).rejects.toBeInstanceOf(ValidationError);
  });
  it("replacing a file makes version 2 with a new id; the old id is superseded", async () => {
    const first = await service.submit(ines, { projectId: 4, milestoneId: 2, ...upload("first.pdf") });
    const second = await service.submit(ines, { projectId: 4, milestoneId: 2, ...upload("second.pdf") });

    expect(first.version).toBe(1);
    expect(second.version).toBe(2);
    expect(second.id).not.toBe(first.id);
    await expect(service.acknowledge(carlos, first.id)).rejects.toMatchObject({ code: "SUPERSEDED" });
    expect((await service.acknowledge(carlos, second.id)).status).toBe("ACKNOWLEDGED");
  });

  it("keeps the uploaded file and gives it back on download", async () => {
    const submission = await service.submit(ines, { projectId: 4, milestoneId: 2, file: new File(["%PDF-1.4 ines"], "ines.pdf", { type: "application/pdf" }), notes: "" });

    const downloaded = await service.download(ines, submission.id);

    expect(downloaded.fileName).toBe("ines.pdf");
    expect(await downloaded.blob.text()).toBe("%PDF-1.4 ines");
    await expect(service.download(ana, submission.id)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("uses the server's error codes for state and acknowledgement conflicts", async () => {
    await expect(service.submit(kate, { projectId: 5, milestoneId: 2, ...upload() })).rejects.toMatchObject({ code: "PROJECT_NOT_OPEN" });
    await expect(service.submit(ana, { projectId: 1, milestoneId: 1, ...upload() })).rejects.toMatchObject({ code: "ALREADY_ACKNOWLEDGED" });
    clock.set("2027-06-01T08:00:00Z");
    await expect(service.submit(ana, { projectId: 1, milestoneId: 3, ...upload("final.zip", "") })).rejects.toMatchObject({ code: "FINAL_DEADLINE_PASSED" });
  });

});

describe("deliverable status helpers", () => {
  const now = new Date("2027-05-20T09:00:00Z");
  const milestone = (type: "INTERMEDIATE" | "FINAL", deadline: string) => ({ id: 1, editionId: 2, name: "M", description: null, position: 1, type, deadline });
  const submission = (status: "SUBMITTED" | "ACKNOWLEDGED", comments: number) =>
    ({ status, comments: Array.from({ length: comments }) } as never);

  it("derives the status of a row", () => {
    expect(deliverableStatus({ milestone: milestone("INTERMEDIATE", "2027-05-25T00:00:00Z"), submission: null }, now)).toBe("NOT_SUBMITTED");
    expect(deliverableStatus({ milestone: milestone("INTERMEDIATE", "2027-05-01T00:00:00Z"), submission: null }, now)).toBe("OVERDUE");
    expect(deliverableStatus({ milestone: milestone("INTERMEDIATE", "2027-05-25T00:00:00Z"), submission: submission("SUBMITTED", 0) }, now)).toBe("WAITING");
    expect(deliverableStatus({ milestone: milestone("INTERMEDIATE", "2027-05-25T00:00:00Z"), submission: submission("SUBMITTED", 1) }, now)).toBe("COMMENTED");
    expect(deliverableStatus({ milestone: milestone("INTERMEDIATE", "2027-05-25T00:00:00Z"), submission: submission("ACKNOWLEDGED", 1) }, now)).toBe("ACKNOWLEDGED");
  });

  it("explains why submitting is blocked", () => {
    const open = { milestone: milestone("INTERMEDIATE", "2027-05-25T00:00:00Z"), submission: null };
    expect(submitBlock("IN_PROGRESS", open, now)).toBeNull();
    expect(submitBlock("PROPOSED", open, now)).toBe("STATE");
    expect(submitBlock("IN_PROGRESS", { ...open, submission: submission("ACKNOWLEDGED", 0) }, now)).toBe("ACKNOWLEDGED");
    expect(submitBlock("IN_PROGRESS", { milestone: milestone("FINAL", "2027-05-01T00:00:00Z"), submission: null }, now)).toBe("DEADLINE");
    expect(submitBlock("IN_PROGRESS", { milestone: milestone("INTERMEDIATE", "2027-05-01T00:00:00Z"), submission: null }, now)).toBeNull();
  });
});
