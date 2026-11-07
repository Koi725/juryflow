import type { HttpClient } from "@/services/common/http-client";
import { NotFoundError, ValidationError } from "@/services/common/service-errors";
import type { EditionService } from "@/services/edition/edition-service";
import type { Actor, FieldErrors } from "@/types/common/common-types";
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

type CriteriaDto = { criteria: Criterion[]; totalWeight: number; complete: boolean; locked?: boolean };

const DEFAULT_SCALE: GradingScale = { min: 0, max: 20 };

/** Server field paths like "criteria[2].weight" become the editor's keys ("weight-2"). */
export function mapCriteriaFieldErrors(fieldErrors: FieldErrors): FieldErrors {
  const mapped: FieldErrors = {};
  for (const [path, message] of Object.entries(fieldErrors)) {
    const match = /^criteria\[(\d+)\]\.(\w+)$/.exec(path);
    if (!match) mapped[path] ??= message;
    else if (match[2] === "name" || match[2] === "weight") mapped[`${match[2]}-${match[1]}`] ??= message;
    else mapped.scale ??= message; // scaleMin, scaleMax, scaleRangeValid
  }
  return mapped;
}

/** Courses, editions, milestones and criteria from the Spring Boot API. All of it is admin-only. */
export class HttpEditionService implements EditionService {
  /** Milestones have a type. */
  readonly capabilities: EditionCapabilities = { milestoneType: true };

  constructor(private readonly http: HttpClient) {}

  listCourses(): Promise<Course[]> {
    return this.http.get<Course[]>("/api/courses");
  }

  createCourse(_actor: Actor, input: CourseInput): Promise<Course> {
    return this.http.post<Course>("/api/courses", { json: { code: input.code.trim(), name: input.name.trim() } });
  }

  updateCourse(_actor: Actor, courseId: number, input: CourseInput): Promise<Course> {
    return this.http.put<Course>(`/api/courses/${courseId}`, { json: { code: input.code.trim(), name: input.name.trim() } });
  }

  async listEditions(): Promise<Edition[]> {
    const courses = await this.listCourses();
    const perCourse = await Promise.all(courses.map((course) => this.http.get<Edition[]>(`/api/courses/${course.id}/editions`)));
    return perCourse.flat().sort((a, b) => b.academicYear.localeCompare(a.academicYear) || a.courseCode.localeCompare(b.courseCode));
  }

  /** Open to every role: a student sees the editions they are enrolled in. */
  async listMyEditions(): Promise<Edition[]> {
    const editions = await this.http.get<Edition[]>("/api/editions/mine");
    return [...editions].sort((a, b) => b.academicYear.localeCompare(a.academicYear) || a.courseCode.localeCompare(b.courseCode));
  }

  async getActiveEdition(): Promise<Edition> {
    const [newest] = await this.listMyEditions();
    if (!newest) throw new NotFoundError("You are not enrolled in any edition yet");
    return newest;
  }

  createEdition(_actor: Actor, input: NewEditionInput): Promise<Edition> {
    return this.http.post<Edition>(`/api/courses/${input.courseId}/editions`, { json: { academicYear: input.academicYear.trim() } });
  }

  updateEdition(_actor: Actor, editionId: number, academicYear: string): Promise<Edition> {
    return this.http.put<Edition>(`/api/editions/${editionId}`, { json: { academicYear: academicYear.trim() } });
  }

  async deleteEdition(_actor: Actor, editionId: number): Promise<void> {
    await this.http.delete(`/api/editions/${editionId}`);
  }

  async getSettings(editionId: number): Promise<EditionSettings> {
    const [edition, milestones, criteria] = await Promise.all([
      this.http.get<Edition>(`/api/editions/${editionId}`),
      this.http.get<Milestone[]>(`/api/editions/${editionId}/milestones`),
      this.http.get<CriteriaDto>(`/api/editions/${editionId}/criteria`),
    ]);
    const first = criteria.criteria[0];
    return {
      edition,
      milestones,
      criteria: criteria.criteria,
      totalWeight: criteria.totalWeight,
      complete: criteria.complete,
      locked: criteria.locked === true,
      scale: first ? { min: first.scaleMin, max: first.scaleMax } : { ...DEFAULT_SCALE },
      formula: "WEIGHTED_AVERAGE_THEN_MEAN",
    };
  }

  async saveMilestone(_actor: Actor, editionId: number, input: MilestoneInput): Promise<EditionSettings> {
    const json = {
      name: input.name.trim(),
      description: input.description?.trim() || null,
      deadline: new Date(input.deadline).toISOString(),
      type: input.type,
    };
    if (input.id) await this.http.put(`/api/editions/${editionId}/milestones/${input.id}`, { json });
    else await this.http.post(`/api/editions/${editionId}/milestones`, { json });
    return this.getSettings(editionId);
  }

  async deleteMilestone(_actor: Actor, editionId: number, milestoneId: number): Promise<EditionSettings> {
    await this.http.delete(`/api/editions/${editionId}/milestones/${milestoneId}`);
    return this.getSettings(editionId);
  }

  async saveCriteria(_actor: Actor, editionId: number, criteria: CriterionInput[], scale: GradingScale): Promise<EditionSettings> {
    const json = {
      criteria: criteria.map((c, index) => ({
        name: c.name.trim(),
        weight: c.weight,
        scaleMin: scale.min,
        scaleMax: scale.max,
        position: index + 1,
      })),
    };
    try {
      await this.http.put(`/api/editions/${editionId}/criteria`, { json });
    } catch (error) {
      if (error instanceof ValidationError) throw new ValidationError(mapCriteriaFieldErrors(error.fieldErrors), error.message);
      throw error;
    }
    return this.getSettings(editionId);
  }

  compareEditions(courseId: number): Promise<EditionComparisonRow[]> {
    return this.http.get<EditionComparisonRow[]>(`/api/courses/${courseId}/editions/comparison`);
  }
}
