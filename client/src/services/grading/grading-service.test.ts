import { beforeEach, describe, expect, it } from "vitest";
import { FixedClock } from "@/services/common/clock";
import { MockUserStore } from "@/services/common/mock-user-store";
import { ConflictError, ForbiddenError, ValidationError } from "@/services/common/service-errors";
import { MockDefenceService } from "@/services/defence/mock-defence-service";
import { MockEditionService } from "@/services/edition/mock-edition-service";
import { finalGrades, formatGrade, mean, weightedAverage } from "@/services/grading/grade-calculator";
import { MockGradingService } from "@/services/grading/mock-grading-service";
import { validateScores } from "@/services/grading/grading-validation";
import { MockProjectService } from "@/services/project/mock-project-service";
import { DEMO_NOW } from "@/data/common/common-data";
import { defenceSeed, sessionSeed } from "@/data/defence/defence-data";
import { ACTIVE_EDITION_ID, archivedComparisons, courseSeed, criterionSeed, editionSeed, milestoneSeed, scaleSeed } from "@/data/edition/edition-data";
import { scoreSeed } from "@/data/grading/grading-data";
import { eventSeed, projectSeed } from "@/data/project/project-data";
import { userSeed } from "@/data/user/user-data";
import type { Actor } from "@/types/common/common-types";
import type { Criterion } from "@/types/edition/edition-types";
import type { ScoreMatrix } from "@/types/grading/grading-types";

const criteria: Criterion[] = criterionSeed.filter((c) => c.editionId === 2);
const carlos: Actor = { userId: 2, role: "PROFESSOR", admin: false };
const marta: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const sofia: Actor = { userId: 4, role: "PROFESSOR", admin: false };
const ana: Actor = { userId: 11, role: "STUDENT", admin: false };

describe("grade calculation", () => {
  it("computes the weighted average of one jury member", () => {
    // 16*30 + 15*30 + 14*20 + 15*20 = 1510 over weight 100
    expect(weightedAverage(criteria, { 1: 16, 2: 15, 3: 14, 4: 15 })).toBeCloseTo(15.1, 10);
  });

  it("weights criteria unevenly", () => {
    expect(weightedAverage(criteria, { 1: 20, 2: 0, 3: 0, 4: 0 })).toBeCloseTo(6, 10);
  });

  it("returns null while a score is missing", () => {
    expect(weightedAverage(criteria, { 1: 16, 2: 15, 3: 14, 4: null })).toBeNull();
    expect(weightedAverage(criteria, undefined)).toBeNull();
  });

  it("averages member grades and ignores members without a complete sheet", () => {
    expect(mean([14, 16, 15])).toBe(15);
    expect(mean([14, null, 16])).toBe(15);
    expect(mean([null, null])).toBeNull();
  });

  it("computes the final grade as the mean of the member weighted averages", () => {
    const students = [{ id: 25, fullName: "Paulo Reis" }];
    const sheets: ScoreMatrix[] = [
      { 25: { 1: 16, 2: 15, 3: 14, 4: 15 } },
      { 25: { 1: 17, 2: 16, 3: 15, 4: 16 } },
      { 25: { 1: 12, 2: 12, 3: 12, 4: 12 } },
    ];

    const [result] = finalGrades(criteria, students, sheets);

    expect(result.memberGrades[0]).toBeCloseTo(15.1, 10);
    expect(result.memberGrades[1]).toBeCloseTo(16.1, 10);
    expect(result.memberGrades[2]).toBeCloseTo(12, 10);
    expect(result.finalGrade).toBeCloseTo((15.1 + 16.1 + 12) / 3, 10);
  });

  it("formats grades with one decimal", () => {
    expect(formatGrade(15.1666)).toBe("15.2");
    expect(formatGrade(null)).toBe("-");
  });

  it("validates the range and completeness", () => {
    const students = [{ id: 25, fullName: "Paulo Reis" }];
    const scale = { min: 0, max: 20 };

    expect(validateScores({ 25: { 1: 21, 2: 5, 3: 5, 4: 5 } }, students, criteria, false)["25-1"]).toMatch(/Between/);
    expect(validateScores({ 25: { 1: 5, 2: null, 3: 5, 4: 5 } }, students, criteria, false)).toEqual({});
    expect(validateScores({ 25: { 1: 5, 2: null, 3: 5, 4: 5 } }, students, criteria, true).sheet).toBeDefined();
  });
});

describe("MockGradingService", () => {
  let service: MockGradingService;
  let projects: MockProjectService;
  let defences: MockDefenceService;

  beforeEach(() => {
    const clock = new FixedClock(DEMO_NOW);
    const users = new MockUserStore(userSeed);
    projects = new MockProjectService(projectSeed, eventSeed, users, clock, ACTIVE_EDITION_ID);
    defences = new MockDefenceService(defenceSeed, sessionSeed, projects, users, clock);
    const editions = new MockEditionService(
      { courses: courseSeed, editions: editionSeed, milestones: milestoneSeed, criteria: criterionSeed, scales: scaleSeed, activeEditionId: ACTIVE_EDITION_ID, archived: archivedComparisons },
      () => ({ projects: 0, closed: 0, averageFinalGrade: null }),
    );
    service = new MockGradingService(scoreSeed, projects, defences, editions, users);
  });

  const full: ScoreMatrix = { 25: { 1: 15, 2: 15, 3: 15, 4: 15 }, 26: { 1: 14, 2: 14, 3: 14, 4: 14 } };

  it("shows the caller's sheet and the sheets of members who already submitted", async () => {
    const sheet = await service.getSheet(carlos, 7);

    expect(sheet.members.map((m) => [m.member.id, m.submitted])).toEqual([[1, true], [2, false], [3, true]]);
    expect(sheet.members[0].scores).not.toBeNull();
    expect(sheet.complete).toBe(false);
  });

  it("hides scores of members who have not submitted from other jury members", async () => {
    const asMarta = await service.getSheet(marta, 7);

    expect(asMarta.members.find((m) => m.member.id === 2)?.scores).toBeNull();
  });

  it("keeps the sheet away from students and unrelated professors", async () => {
    await expect(service.getSheet(ana, 7)).rejects.toBeInstanceOf(ForbiddenError);
    await expect(service.getSheet(sofia, 7)).resolves.toBeTruthy(); // supervisor of project 7
    await expect(service.getSheet(carlos, 1)).rejects.toBeInstanceOf(ConflictError);
  });

  it("saves a draft without submitting", async () => {
    const sheet = await service.saveScores(carlos, 7, { 25: { 1: 15, 2: null, 3: null, 4: null } });

    expect(sheet.members.find((m) => m.member.id === 2)?.submitted).toBe(false);
    expect(sheet.members.find((m) => m.member.id === 2)?.scores?.[25][1]).toBe(15);
  });

  it("refuses an incomplete or out-of-range submission", async () => {
    await expect(service.submitScores(carlos, 7, { 25: { 1: 15 } })).rejects.toBeInstanceOf(ValidationError);
    await expect(service.submitScores(carlos, 7, { ...full, 25: { 1: 25, 2: 15, 3: 15, 4: 15 } })).rejects.toBeInstanceOf(ValidationError);
    expect(projects.peek(7).state).toBe("DEFENDED");
  });

  it("grades the project when the last member submits, and then locks it", async () => {
    const sheet = await service.submitScores(carlos, 7, full);

    expect(sheet.complete).toBe(true);
    expect(projects.peek(7).state).toBe("GRADED");
    await expect(service.submitScores(carlos, 7, full)).rejects.toBeInstanceOf(ConflictError);

    const finals = await service.getFinalGrades(carlos, 7);
    const paulo = finals.find((f) => f.student.id === 25)!;
    expect(paulo.finalGrade).toBeCloseTo((15.1 + 16.1 + 15) / 3, 10);
  });

  it("does not grade the project while a member is missing", async () => {
    const finals = await service.getFinalGrades(marta, 7);

    expect(finals[0].memberGrades).toHaveLength(3);
    expect(finals[0].memberGrades[1]).toBeNull();
    expect(finals[0].finalGrade).toBeCloseTo((15.1 + 16.1) / 2, 10);
  });

  it("only lets jury members write", async () => {
    await expect(service.saveScores(sofia, 7, full)).rejects.toBeInstanceOf(ForbiddenError);
  });

describe("grade scale", () => {
  const tenPoint: Criterion[] = [
    { id: 1, editionId: 2, name: "Report", weight: 50, scaleMin: 0, scaleMax: 10, position: 1 },
    { id: 2, editionId: 2, name: "Defence", weight: 50, scaleMin: 0, scaleMax: 20, position: 2 },
  ];

  it("normalises every score to the fixed 0-20 scale before weighting", () => {
    // 8/10 -> 16, 12/20 -> 12; (16 + 12) / 2 = 14
    expect(weightedAverage(tenPoint, { 1: 8, 2: 12 })).toBeCloseTo(14, 10);
  });

  it("checks a score against its own criterion's scale", () => {
    const students = [{ id: 25, fullName: "Paulo Reis" }];

    expect(validateScores({ 25: { 1: 11, 2: 20 } }, students, tenPoint, false)["25-1"]).toBe("Between 0 and 10");
    expect(validateScores({ 25: { 1: 10, 2: 20 } }, students, tenPoint, true)).toEqual({});
  });
});
});
