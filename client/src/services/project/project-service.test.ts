import { beforeEach, describe, expect, it } from "vitest";
import { createMockServices } from "@/services";
import { FixedClock } from "@/services/common/clock";
import { MockUserStore } from "@/services/common/mock-user-store";
import { ConflictError, ForbiddenError, ValidationError } from "@/services/common/service-errors";
import { MockProjectService } from "@/services/project/mock-project-service";
import { ALLOWED_TRANSITIONS, allowedDecisions, canTransition, isTerminal, nextStates, timelineSteps } from "@/services/project/project-workflow";
import { validateDecision, validateProposal } from "@/services/project/project-validation";
import { DEMO_NOW } from "@/data/common/common-data";
import { ACTIVE_EDITION_ID } from "@/data/edition/edition-data";
import { eventSeed, projectSeed } from "@/data/project/project-data";
import { userSeed } from "@/data/user/user-data";
import { WORKFLOW_STATES } from "@/types/project/project-types";
import type { Actor } from "@/types/common/common-types";
import type { ProposalInput } from "@/types/project/project-types";

const ana: Actor = { userId: 11, role: "STUDENT", admin: false };
const bruno: Actor = { userId: 12, role: "STUDENT", admin: false };
const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false };
const marta: Actor = { userId: 1, role: "PROFESSOR", admin: true };

const proposal: ProposalInput = {
  editionId: 2,
  theme: "Smart irrigation controller",
  summary: "A controller that waters the campus gardens using soil sensors and the weather forecast.",
  memberIds: [12, 27],
};

describe("workflow state machine", () => {
  it("defines a rule for every state", () => {
    expect(Object.keys(ALLOWED_TRANSITIONS).sort()).toEqual([...WORKFLOW_STATES].sort());
  });

  it("allows exactly the documented transitions", () => {
    expect(nextStates("UNDER_EVALUATION")).toEqual(["APPROVED", "REJECTED", "CHANGES_REQUESTED"]);
    expect(canTransition("PROPOSED", "UNDER_EVALUATION")).toBe(true);
    expect(canTransition("CHANGES_REQUESTED", "PROPOSED")).toBe(true);
    expect(canTransition("GRADED", "CLOSED")).toBe(true);
  });

  it("refuses skipping and going back", () => {
    expect(canTransition("PROPOSED", "APPROVED")).toBe(false);
    expect(canTransition("APPROVED", "UNDER_EVALUATION")).toBe(false);
    expect(canTransition("IN_PROGRESS", "DEFENDED")).toBe(false);
  });

  it("treats rejected and closed as terminal", () => {
    expect(isTerminal("REJECTED")).toBe(true);
    expect(isTerminal("CLOSED")).toBe(true);
    expect(isTerminal("IN_PROGRESS")).toBe(false);
  });

  it("offers decisions only while a proposal is under evaluation", () => {
    expect(allowedDecisions("UNDER_EVALUATION")).toEqual(["APPROVE", "REJECT", "REQUEST_CHANGES"]);
    expect(allowedDecisions("PROPOSED")).toEqual([]);
    expect(allowedDecisions("APPROVED")).toEqual([]);
  });
});

describe("proposal validation", () => {
  it("accepts a good proposal", () => {
    expect(validateProposal(proposal)).toEqual({});
  });

  it("checks theme, summary and group size", () => {
    const errors = validateProposal({ ...proposal, theme: "ab", summary: "short", memberIds: [12] });

    expect(Object.keys(errors).sort()).toEqual(["members", "summary", "theme"]);
  });

  it("refuses a repeated member", () => {
    expect(validateProposal({ ...proposal, memberIds: [12, 12] }).members).toMatch(/twice/);
  });

  it("requires a comment to reject or request changes, and a supervisor to approve", () => {
    expect(validateDecision({ decision: "REJECT", comment: "" }).comment).toBeDefined();
    expect(validateDecision({ decision: "REQUEST_CHANGES", comment: "  " }).comment).toBeDefined();
    expect(validateDecision({ decision: "APPROVE", comment: "" }).supervisorId).toBeDefined();
    expect(validateDecision({ decision: "APPROVE", comment: "", supervisorId: 2 })).toEqual({});
  });
});

describe("MockProjectService", () => {
  let service: MockProjectService;
  beforeEach(() => {
    service = new MockProjectService(projectSeed, eventSeed, new MockUserStore(userSeed), new FixedClock(DEMO_NOW), ACTIVE_EDITION_ID);
  });

  it("returns the project of the calling student only", async () => {
    expect((await service.getMyProject(ana))?.id).toBe(1);
    expect(await service.getMyProject(bruno)).toBeNull();
    await expect(service.getProject(bruno, 1)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("creates a proposal in PROPOSED and writes a history entry", async () => {
    const project = await service.createProposal(bruno, proposal);

    expect(project.state).toBe("PROPOSED");
    expect(project.members.map((m) => m.id)).toEqual([12, 27]);
    const events = await service.listEvents(bruno, project.id);
    expect(events).toHaveLength(1);
    expect(events[0]).toMatchObject({ action: "Submitted proposal", fromState: null, toState: "PROPOSED" });
  });

  it("refuses a student who already has a project, and members who are taken", async () => {
    await expect(service.createProposal(ana, proposal)).rejects.toBeInstanceOf(ConflictError);
    await expect(service.createProposal(bruno, { ...proposal, memberIds: [12, 13] })).rejects.toBeInstanceOf(ValidationError);
  });

  it("lists candidate members without students of other projects", async () => {
    const ids = (await service.listCandidateMembers(bruno, 2)).map((s) => s.id);

    expect(ids).toEqual([12, 27, 28]);
  });

  it("walks a proposal through start evaluation and approval with a supervisor", async () => {
    const started = await service.startEvaluation(carlos, 2);
    expect(started.state).toBe("UNDER_EVALUATION");

    const approved = await service.decideProposal(marta, 2, { decision: "APPROVE", comment: "Good", supervisorId: 3 });

    expect(approved.state).toBe("SUPERVISOR_ASSIGNED");
    expect(approved.supervisor?.id).toBe(3);
    const events = await service.listEvents(marta, 2);
    expect(events.map((e) => e.toState)).toEqual(["SUPERVISOR_ASSIGNED", "APPROVED", "UNDER_EVALUATION", "PROPOSED"]);
  });

  it("rejects a proposal and records the comment", async () => {
    await service.startEvaluation(carlos, 2);

    const rejected = await service.decideProposal(carlos, 2, { decision: "REJECT", comment: "Out of scope for the course." });

    expect(rejected.state).toBe("REJECTED");
    expect(rejected.reviewComment).toBe("Out of scope for the course.");
  });

  it("requests changes, then the students edit and resubmit", async () => {
    await service.decideProposal(carlos, 3, { decision: "REQUEST_CHANGES", comment: "Describe the privacy rules." });
    const gina: Actor = { userId: 17, role: "STUDENT", admin: false };

    const resubmitted = await service.resubmitProposal(gina, 3, {
      editionId: 2,
      theme: "Student wellbeing check-in",
      summary: "Anonymous weekly check-in form with a clear privacy policy and aggregated reports only.",
      memberIds: [17, 18],
    });

    expect(resubmitted.state).toBe("PROPOSED");
    expect(resubmitted.reviewComment).toBeNull();
  });

  it("refuses transitions the state machine does not allow", async () => {
    await expect(service.decideProposal(carlos, 2, { decision: "APPROVE", comment: "", supervisorId: 2 })).rejects.toBeInstanceOf(ConflictError);
    await expect(service.startEvaluation(carlos, 1)).rejects.toBeInstanceOf(ConflictError);
    expect((await service.getProject(carlos, 2)).state).toBe("PROPOSED");
  });

  it("keeps the state unchanged when the supervisor is not a professor", async () => {
    await service.startEvaluation(carlos, 2);

    await expect(service.decideProposal(carlos, 2, { decision: "APPROVE", comment: "", supervisorId: 11 })).rejects.toBeInstanceOf(ValidationError);

    expect((await service.getProject(carlos, 2)).state).toBe("UNDER_EVALUATION");
  });

  it("does not let students evaluate", async () => {
    await expect(service.startEvaluation(ana, 2)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("frees the students of a rejected project", async () => {
    await service.startEvaluation(carlos, 2);
    await service.decideProposal(carlos, 2, { decision: "REJECT", comment: "Not feasible in a semester." });
    const eva: Actor = { userId: 15, role: "STUDENT", admin: false };

    expect(await service.getMyProject(eva)).toBeNull();
    expect((await service.listCandidateMembers(eva, 2)).map((s) => s.id)).toContain(15);
  });

  it("lists projects by state and by supervisor", async () => {
    expect((await service.listByStates(carlos, ["PROPOSED", "UNDER_EVALUATION"])).map((p) => p.id)).toEqual([2, 3]);
    expect((await service.listSupervised(carlos)).map((item) => item.project.id)).toEqual([1, 4, 5]);
  });
  it("keeps a rejected project in the list but not as the current one", async () => {
    await service.startEvaluation(carlos, 2);
    await service.decideProposal(carlos, 2, { decision: "REJECT", comment: "Not feasible in a semester." });
    const eva: Actor = { userId: 15, role: "STUDENT", admin: false };

    expect((await service.listMyProjects(eva)).map((p) => p.state)).toEqual(["REJECTED"]);
    expect(await service.getMyProject(eva)).toBeNull();
  });

  it("needs a known edition and uses the server's codes", async () => {
    await expect(service.createProposal(bruno, { ...proposal, editionId: 99 })).rejects.toBeInstanceOf(ValidationError);
    await service.createProposal(bruno, proposal);
    await expect(service.createProposal(bruno, proposal)).rejects.toMatchObject({ code: "ALREADY_IN_PROJECT" });
    await expect(service.startEvaluation(carlos, 1)).rejects.toMatchObject({ code: "ILLEGAL_TRANSITION" });
  });

  it("tells the supervisor which projects wait for a review or a defence", async () => {
    const items = await service.listSupervised(carlos);

    expect(items.every((item) => typeof item.awaitingReview === "boolean")).toBe(true);
    expect(items.find((item) => item.project.state === "FINAL_SUBMITTED")?.needsDefence).toBe(true);
  });

});

describe("timeline steps", () => {
  it("marks earlier steps done, the current one, and later steps todo", () => {
    const steps = timelineSteps("IN_PROGRESS");

    expect(steps.map((s) => s.status)).toEqual(["done", "done", "done", "done", "current", "todo", "todo", "todo", "todo", "todo"]);
  });

  it("shows a closed project as completely done", () => {
    expect(timelineSteps("CLOSED").filter((s) => s.status === "done")).toHaveLength(9);
  });

  it("shows the side step for changes requested and rejected", () => {
    expect(timelineSteps("CHANGES_REQUESTED").map((s) => s.state).slice(0, 4)).toEqual(["PROPOSED", "UNDER_EVALUATION", "CHANGES_REQUESTED", "APPROVED"]);
    expect(timelineSteps("REJECTED").map((s) => s.state)).toEqual(["PROPOSED", "UNDER_EVALUATION", "REJECTED"]);
    expect(timelineSteps("REJECTED").at(-1)?.status).toBe("current");
  });

describe("final grade and supervisor reassignment (mock)", () => {
  it("keeps the student's grade back until the project is closed", async () => {
    const service = new MockProjectService(projectSeed, eventSeed, new MockUserStore(userSeed), new FixedClock(DEMO_NOW), ACTIVE_EDITION_ID);
    const paulo: Actor = { userId: 25, role: "STUDENT", admin: false };

    await expect(service.getMyGrade(paulo, 7)).rejects.toMatchObject({ code: "GRADE_NOT_AVAILABLE" });
    await expect(service.getMyGrade(ana, 7)).rejects.toBeInstanceOf(ForbiddenError); // not a member
    await expect(service.getMyGrade(carlos, 7)).rejects.toBeInstanceOf(ForbiddenError);
  });

  it("gives a member their grade and the closing date once closed", async () => {
    const services = createMockServices();
    const paulo: Actor = { userId: 25, role: "STUDENT", admin: false };
    const grades = { 25: { 1: 15, 2: 15, 3: 15, 4: 15 }, 26: { 1: 14, 2: 14, 3: 14, 4: 14 } };
    await services.grading.submitScores(carlos, 7, grades);
    await services.minutes.closeProject(carlos, 7);

    const mine = await services.projects.getMyGrade(paulo, 7);

    expect(mine).toMatchObject({ studentId: 25, scale: 20 });
    expect(mine.finalGrade).toBeGreaterThan(0);
    expect(mine.finalGrade).toBeLessThanOrEqual(20);
    expect(new Date(mine.closedAt).toISOString()).toBe("2027-05-20T09:00:00.000Z");
  });

  it("lets only an admin change the supervisor, logs it, and refuses once the defence is scheduled", async () => {
    const service = new MockProjectService(projectSeed, eventSeed, new MockUserStore(userSeed), new FixedClock(DEMO_NOW), ACTIVE_EDITION_ID);

    const changed = await service.reassignSupervisor(marta, 1, 4);

    expect(changed.supervisor?.id).toBe(4);
    expect((await service.listEvents(marta, 1))[0]).toMatchObject({ action: "SUPERVISOR_REASSIGNED", comment: "from Carlos Mendes (#2) to Sofia Lima (#4)" });
    await expect(service.reassignSupervisor(carlos, 1, 3)).rejects.toBeInstanceOf(ForbiddenError);
    await expect(service.reassignSupervisor(marta, 1, 4)).rejects.toBeInstanceOf(ValidationError); // same professor
    await expect(service.reassignSupervisor(marta, 1, 11)).rejects.toBeInstanceOf(ValidationError); // a student
    await expect(service.reassignSupervisor(marta, 6, 4)).rejects.toMatchObject({ code: "SUPERVISOR_CHANGE_NOT_ALLOWED" }); // defence scheduled
  });
});
});
