import { requireAdmin } from "@/services/common/access";
import { NotFoundError, ValidationError } from "@/services/common/service-errors";
import type { EditionService } from "@/services/edition/edition-service";
import { validateCriteria, validateMilestone, validateNewEdition } from "@/services/edition/edition-validation";
import type { Actor } from "@/types/common/common-types";
import type {
  Course,
  Criterion,
  CriterionInput,
  Edition,
  EditionComparison,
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
  archived: Record<number, Pick<EditionComparison, "projects" | "closed" | "averageFinalGrade">>;
};

type Figures = Pick<EditionComparison, "projects" | "closed" | "averageFinalGrade">;

export type ActiveEditionStats = () => Figures | Promise<Figures>;

const DEFAULT_SCALE: GradingScale = { min: 0, max: 20 };

export class MockEditionService implements EditionService {
  private courses: Course[];
  private editions: Edition[];
  private milestones: Milestone[];
  private criteria: Criterion[];
  private scales: Record<number, GradingScale>;
  private nextId = 1000;

  constructor(
    private readonly seed: EditionSeed,
    private readonly activeStats: ActiveEditionStats,
  ) {
    this.courses = seed.courses.map((c) => ({ ...c }));
    this.editions = seed.editions.map((e) => ({ ...e, course: { ...e.course } }));
    this.milestones = seed.milestones.map((m) => ({ ...m }));
    this.criteria = seed.criteria.map((c) => ({ ...c }));
    this.scales = Object.fromEntries(Object.entries(seed.scales).map(([id, scale]) => [id, { ...scale }]));
  }

  async listCourses(): Promise<Course[]> {
    return this.courses.map((c) => ({ ...c }));
  }

  async listEditions(): Promise<Edition[]> {
    return [...this.editions].sort((a, b) => b.academicYear.localeCompare(a.academicYear)).map((e) => ({ ...e }));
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
    const edition: Edition = { id: this.nextId++, course: { ...course }, academicYear: input.academicYear.trim() };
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

    const values = { name: input.name.trim(), type: input.type, deadline: new Date(input.deadline).toISOString() };
    const existing = input.id ? this.milestones.find((m) => m.id === input.id && m.editionId === editionId) : undefined;
    if (existing) Object.assign(existing, values);
    else this.milestones.push({ id: this.nextId++, editionId, ...values });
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
    const errors = validateCriteria(criteria, scale);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    this.criteria = this.criteria.filter((c) => c.editionId !== editionId);
    for (const input of criteria) {
      this.criteria.push({ id: input.id ?? this.nextId++, editionId, name: input.name.trim(), weight: input.weight });
    }
    this.scales[editionId] = { ...scale };
    return this.settingsOf(editionId);
  }

  async compare(): Promise<EditionComparison[]> {
    const rows: EditionComparison[] = [];
    for (const edition of await this.listEditions()) {
      const figures = edition.id === this.seed.activeEditionId ? await this.activeStats() : this.seed.archived[edition.id];
      rows.push({ edition, ...(figures ?? { projects: 0, closed: 0, averageFinalGrade: null }) });
    }
    return rows;
  }

  private settingsOf(editionId: number): EditionSettings {
    return {
      edition: this.requireEdition(editionId),
      milestones: this.milestones
        .filter((m) => m.editionId === editionId)
        .sort((a, b) => a.deadline.localeCompare(b.deadline))
        .map((m) => ({ ...m })),
      criteria: this.criteria.filter((c) => c.editionId === editionId).map((c) => ({ ...c })),
      scale: { ...(this.scales[editionId] ?? DEFAULT_SCALE) },
      formula: "WEIGHTED_AVERAGE_THEN_MEAN",
    };
  }

  private requireEdition(editionId: number): Edition {
    const edition = this.editions.find((e) => e.id === editionId);
    if (!edition) throw new NotFoundError("Edition not found");
    return { ...edition, course: { ...edition.course } };
  }
}
