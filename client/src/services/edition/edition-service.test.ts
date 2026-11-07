import { beforeEach, describe, expect, it } from "vitest";
import { ForbiddenError, NotFoundError, ValidationError } from "@/services/common/service-errors";
import { MockEditionService } from "@/services/edition/mock-edition-service";
import { validateCriteria, validateMilestone, validateNewEdition } from "@/services/edition/edition-validation";
import { comparisonSeed, ACTIVE_EDITION_ID, courseSeed, criterionSeed, editionSeed, milestoneSeed, scaleSeed } from "@/data/edition/edition-data";
import type { Actor } from "@/types/common/common-types";

const admin: Actor = { userId: 1, role: "PROFESSOR", admin: true };
const professor: Actor = { userId: 2, role: "PROFESSOR", admin: false };

function createService() {
  return new MockEditionService(
    {
      courses: courseSeed,
      editions: editionSeed,
      milestones: milestoneSeed,
      criteria: criterionSeed,
      scales: scaleSeed,
      activeEditionId: ACTIVE_EDITION_ID,
      comparisons: comparisonSeed,
    },
  );
}

describe("edition validation", () => {
  const existing = editionSeed;

  it("accepts a following academic year", () => {
    expect(validateNewEdition({ courseId: 1, academicYear: "2027/2028" }, existing)).toEqual({});
  });

  it("rejects bad formats, non-consecutive years and duplicates", () => {
    expect(validateNewEdition({ courseId: 1, academicYear: "2027-28" }, existing).academicYear).toMatch(/format/);
    expect(validateNewEdition({ courseId: 1, academicYear: "2027/2029" }, existing).academicYear).toMatch(/follow/);
    expect(validateNewEdition({ courseId: 1, academicYear: "2026/2027" }, existing).academicYear).toMatch(/already/);
    expect(validateNewEdition({ courseId: 0, academicYear: "2027/2028" }, existing).courseId).toBeDefined();
  });

  it("allows only one final submission per edition", () => {
    const others = milestoneSeed.filter((m) => m.editionId === 2);

    expect(validateMilestone({ name: "Another final", type: "FINAL", deadline: "2027-06-01T10:00:00Z" }, others).type).toBeDefined();
    expect(validateMilestone({ name: "Milestone 3", type: "INTERMEDIATE", deadline: "2027-06-01T10:00:00Z" }, others)).toEqual({});
  });

  it("requires weights adding up to 100 and a sane scale", () => {
    const ok = [{ name: "Report", weight: 60 }, { name: "Defence", weight: 40 }];

    expect(validateCriteria(ok, { min: 0, max: 20 })).toEqual({});
    expect(validateCriteria([{ name: "Report", weight: 60 }, { name: "Defence", weight: 30 }], { min: 0, max: 20 }).criteria).toMatch(/90/);
    expect(validateCriteria(ok, { min: 5, max: 5 }).scale).toBeDefined();
    expect(validateCriteria([], { min: 0, max: 20 }).criteria).toBeDefined();
    expect(validateCriteria([{ name: "Report", weight: 50 }, { name: "report", weight: 50 }], { min: 0, max: 20 })["name-1"]).toMatch(/Duplicate/);
  });
});

describe("MockEditionService", () => {
  let service: MockEditionService;
  beforeEach(() => {
    service = createService();
  });

  it("lists editions newest first and returns the active one", async () => {
    expect((await service.listEditions()).map((e) => e.academicYear)).toEqual(["2026/2027", "2025/2026"]);
    expect((await service.getActiveEdition()).id).toBe(ACTIVE_EDITION_ID);
  });

  it("creates an edition for admins only", async () => {
    await expect(service.createEdition(professor, { courseId: 1, academicYear: "2027/2028" })).rejects.toBeInstanceOf(ForbiddenError);

    const edition = await service.createEdition(admin, { courseId: 1, academicYear: "2027/2028" });

    expect(edition.academicYear).toBe("2027/2028");
    expect((await service.getSettings(edition.id)).milestones).toEqual([]);
  });

  it("keeps editions isolated", async () => {
    const current = await service.getSettings(2);
    const previous = await service.getSettings(1);

    expect(current.criteria).toHaveLength(4);
    expect(previous.criteria).toHaveLength(2);
    expect(current.milestones.every((m) => m.editionId === 2)).toBe(true);
  });

  it("saves a milestone and sorts by deadline", async () => {
    const settings = await service.saveMilestone(admin, 2, { name: "Early check", type: "INTERMEDIATE", deadline: "2027-01-31T23:59:00Z" });

    expect(settings.milestones[0].name).toBe("Early check");
  });

  it("refuses invalid criteria and saves valid ones", async () => {
    await expect(service.saveCriteria(admin, 2, [{ name: "Only", weight: 50 }], { min: 0, max: 20 })).rejects.toBeInstanceOf(ValidationError);

    const settings = await service.saveCriteria(admin, 2, [{ name: "Only", weight: 100 }], { min: 0, max: 10 });

    expect(settings.criteria).toHaveLength(1);
    expect(settings.scale).toEqual({ min: 0, max: 10 });
  });

  it("compares the editions of a course side by side", async () => {
    const rows = await service.compareEditions(1);

    expect(rows.map((r) => r.academicYear)).toEqual(["2026/2027", "2025/2026"]);
    expect(rows[1]).toMatchObject({ averageFinalGrade: 14.6, projects: { total: 12 } });
    expect(rows[1].gradeDistribution.map((b) => b.count)).toEqual([1, 4, 13, 8]);
    await expect(service.compareEditions(99)).rejects.toBeInstanceOf(NotFoundError);
  });

  it("locks the criteria once a jury sheet was submitted", async () => {
    service.setLockProbe(() => true);

    expect((await service.getSettings(2)).locked).toBe(true);
    await expect(service.saveCriteria(admin, 2, [{ name: "Only", weight: 100 }], { min: 0, max: 20 })).rejects.toMatchObject({ code: "CRITERIA_LOCKED" });
  });

  it("changes the academic year, checking the format and duplicates", async () => {
    expect((await service.updateEdition(admin, 1, "2024/2025")).academicYear).toBe("2024/2025");
    await expect(service.updateEdition(admin, 1, "2026/2027")).rejects.toBeInstanceOf(ValidationError); // PROJ already has it
    await expect(service.updateEdition(admin, 1, "2024/2026")).rejects.toBeInstanceOf(ValidationError);
    await expect(service.updateEdition(professor, 1, "2024/2025")).rejects.toBeInstanceOf(ForbiddenError);
    await expect(service.updateEdition(admin, 99, "2024/2025")).rejects.toBeInstanceOf(NotFoundError);
  });

  it("deletes an empty edition with its milestones and criteria, and refuses one in use", async () => {
    service.setUsageProbe((id) => id === 2);

    await expect(service.deleteEdition(admin, 2)).rejects.toMatchObject({ code: "EDITION_NOT_EMPTY" });
    await service.deleteEdition(admin, 1);
    expect((await service.listEditions()).map((e) => e.id)).toEqual([2]);
    await expect(service.getSettings(1)).rejects.toBeInstanceOf(NotFoundError);
    await expect(service.deleteEdition(professor, 2)).rejects.toBeInstanceOf(ForbiddenError);
  });
});
