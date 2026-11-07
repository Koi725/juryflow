import { requireAdmin } from "@/services/common/access";
import { ConflictError, NotFoundError, ValidationError } from "@/services/common/service-errors";
import type { EditionService } from "@/services/edition/edition-service";
import { validateCourse, validateCriteria, validateMilestone, validateNewEdition } from "@/services/edition/edition-validation";
import type { Actor } from "@/types/common/common-types";
import type {
  Course,
  CourseInput,
  Criterion,
  CriterionInput,
  Edition,
  EditionCapabilities,
  EditionComparisonRow,
  EditionSettings,
  GradingScale,
  Milestone,
  MilestoneInput,
  NewEditionInput,
} from "@/types/edition/edition-types";

export type EditionSeed = {
  courses: Course[];
  editions: Edition[];
  milestones: Milestone[];
  criteria: Criterion[];
  scales: Record<number, GradingScale>;
  activeEditionId: number;
  /** Comparison figures by course id (static demo data). */
  comparisons: Record<number, EditionComparisonRow[]>;
};

const DEFAULT_SCALE: GradingScale = { min: 0, max: 20 };
const round2 = (value: number) => Math.round(value * 100) / 100;

export class MockEditionService implements EditionService {
  readonly capabilities: EditionCapabilities = { milestoneType: true };

  private courses: Course[];
  private editions: Edition[];
  private milestones: Milestone[];
  private criteria: Criterion[];
  private scales: Record<number, GradingScale>;
  private nextId = 1000;

  /** The grading mock tells whether a jury sheet of the edition was submitted (criteria are then locked). */
  private lockProbe: (editionId: number) => boolean = () => false;
  /** The other mocks tell whether an edition has enrolments or projects (it cannot be deleted then). */
  private usageProbe: (editionId: number) => boolean = () => false;

  constructor(private readonly seed: EditionSeed) {
    this.courses = seed.courses.map((c) => ({ ...c }));
    this.editions = seed.editions.map((e) => ({ ...e }));
    this.milestones = seed.milestones.map((m) => ({ ...m }));
    this.criteria = seed.criteria.map((c) => ({ ...c }));
    this.scales = Object.fromEntries(Object.entries(seed.scales).map(([id, scale]) => [id, { ...scale }]));
  }

  async listCourses(): Promise<Course[]> {
    return this.courses.map((c) => ({ ...c }));
  }

  async createCourse(actor: Actor, input: CourseInput): Promise<Course> {
    requireAdmin(actor);
    const errors = validateCourse(input, this.courses);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);
    const course: Course = { id: this.nextId++, code: input.code.trim(), name: input.name.trim() };
    this.courses.push(course);
    return { ...course };
  }

  async updateCourse(actor: Actor, courseId: number, input: CourseInput): Promise<Course> {
    requireAdmin(actor);
    const course = this.courses.find((c) => c.id === courseId);
    if (!course) throw new NotFoundError("Course not found");
    const errors = validateCourse(input, this.courses.filter((c) => c.id !== courseId));
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);
    Object.assign(course, { code: input.code.trim(), name: input.name.trim() });
    this.editions.filter((e) => e.courseId === courseId).forEach((e) => Object.assign(e, { courseCode: course.code, courseName: course.name }));
    return { ...course };
  }

  async listEditions(): Promise<Edition[]> {
    return [...this.editions].sort((a, b) => b.academicYear.localeCompare(a.academicYear)).map((e) => ({ ...e }));
  }

  async listMyEditions(): Promise<Edition[]> {
    return this.listEditions();
  }

  async getActiveEdition(): Promise<Edition> {
    return this.requireEdition(this.seed.activeEditionId);
  }

  async getSettings(editionId: number): Promise<EditionSettings> {
    return this.settingsOf(editionId);
  }

  async createEdition(actor: Actor, input: NewEditionInput): Promise<Edition> {
    requireAdmin(actor);
    const errors = validateNewEdition(input, this.editions);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    const course = this.courses.find((c) => c.id === input.courseId);
    if (!course) throw new NotFoundError("Course not found");
    const edition: Edition = {
      id: this.nextId++,
      courseId: course.id,
      courseCode: course.code,
      courseName: course.name,
      academicYear: input.academicYear.trim(),
    };
    this.editions.push(edition);
    this.scales[edition.id] = { ...DEFAULT_SCALE };
    return { ...edition };
  }

  async saveMilestone(actor: Actor, editionId: number, input: MilestoneInput): Promise<EditionSettings> {
    requireAdmin(actor);
    this.requireEdition(editionId);
    const others = this.milestones.filter((m) => m.editionId === editionId);
    const errors = validateMilestone(input, others);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    const values = {
      name: input.name.trim(),
      description: input.description?.trim() || null,
      type: input.type,
      deadline: new Date(input.deadline).toISOString(),
    };
    const existing = input.id ? this.milestones.find((m) => m.id === input.id && m.editionId === editionId) : undefined;
    if (existing) Object.assign(existing, values);
    else this.milestones.push({ id: this.nextId++, editionId, position: Math.max(0, ...others.map((m) => m.position)) + 1, ...values });
    return this.settingsOf(editionId);
  }

  async deleteMilestone(actor: Actor, editionId: number, milestoneId: number): Promise<EditionSettings> {
    requireAdmin(actor);
    this.requireEdition(editionId);
    this.milestones = this.milestones.filter((m) => !(m.id === milestoneId && m.editionId === editionId));
    return this.settingsOf(editionId);
  }

  async saveCriteria(actor: Actor, editionId: number, criteria: CriterionInput[], scale: GradingScale): Promise<EditionSettings> {
    requireAdmin(actor);
    this.requireEdition(editionId);
    if (this.lockProbe(editionId)) throw new ConflictError("A jury sheet was already submitted, so the criteria cannot be changed any more", "CRITERIA_LOCKED");
    const errors = validateCriteria(criteria, scale);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    this.criteria = this.criteria.filter((c) => c.editionId !== editionId);
    criteria.forEach((input, index) => {
      this.criteria.push({
        id: input.id ?? this.nextId++,
        editionId,
        name: input.name.trim(),
        weight: input.weight,
        scaleMin: scale.min,
        scaleMax: scale.max,
        position: index + 1,
      });
    });
    this.scales[editionId] = { ...scale };
    return this.settingsOf(editionId);
  }

  async compareEditions(courseId: number): Promise<EditionComparisonRow[]> {
    if (!this.courses.some((c) => c.id === courseId)) throw new NotFoundError("Course not found");
    const rows = this.seed.comparisons[courseId] ?? [];
    return rows.map((row) => ({ ...row, projects: { ...row.projects, byState: { ...row.projects.byState } }, gradeDistribution: row.gradeDistribution.map((b) => ({ ...b })) }));
  }

  async updateEdition(actor: Actor, editionId: number, academicYear: string): Promise<Edition> {
    requireAdmin(actor);
    const edition = this.editions.find((e) => e.id === editionId);
    if (!edition) throw new NotFoundError("Edition not found");
    const errors = validateNewEdition({ courseId: edition.courseId, academicYear }, this.editions.filter((e) => e.id !== editionId));
    if (errors.academicYear) throw new ValidationError({ academicYear: errors.academicYear });
    edition.academicYear = academicYear.trim();
    return { ...edition };
  }

  async deleteEdition(actor: Actor, editionId: number): Promise<void> {
    requireAdmin(actor);
    if (!this.editions.some((e) => e.id === editionId)) throw new NotFoundError("Edition not found");
    if (this.usageProbe(editionId)) throw new ConflictError("The edition has enrolments or projects and cannot be deleted", "EDITION_NOT_EMPTY");
    this.editions = this.editions.filter((e) => e.id !== editionId);
    this.milestones = this.milestones.filter((m) => m.editionId !== editionId);
    this.criteria = this.criteria.filter((c) => c.editionId !== editionId);
    delete this.scales[editionId];
  }

  setUsageProbe(probe: (editionId: number) => boolean): void {
    this.usageProbe = probe;
  }

  setLockProbe(probe: (editionId: number) => boolean): void {
    this.lockProbe = probe;
  }

  private settingsOf(editionId: number): EditionSettings {
    const criteria = this.criteria.filter((c) => c.editionId === editionId).sort((a, b) => a.position - b.position);
    const totalWeight = round2(criteria.reduce((sum, c) => sum + c.weight, 0));
    return {
      edition: this.requireEdition(editionId),
      milestones: this.milestones
        .filter((m) => m.editionId === editionId)
        .sort((a, b) => a.deadline.localeCompare(b.deadline))
        .map((m) => ({ ...m })),
      criteria: criteria.map((c) => ({ ...c })),
      totalWeight,
      complete: totalWeight === 100,
      locked: this.lockProbe(editionId),
      scale: { ...(this.scales[editionId] ?? DEFAULT_SCALE) },
      formula: "WEIGHTED_AVERAGE_THEN_MEAN",
    };
  }

  private requireEdition(editionId: number): Edition {
    const edition = this.editions.find((e) => e.id === editionId);
    if (!edition) throw new NotFoundError("Edition not found");
    return { ...edition };
  }
}
