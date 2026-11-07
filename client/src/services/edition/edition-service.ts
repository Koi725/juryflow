import type { Actor } from "@/types/common/common-types";
import type {
  Course,
  CourseInput,
  CriterionInput,
  Edition,
  EditionCapabilities,
  EditionComparisonRow,
  EditionSettings,
  GradingScale,
  MilestoneInput,
  NewEditionInput,
} from "@/types/edition/edition-types";

/** Mirrors /api/courses, /api/courses/{id}/editions, /api/editions/{id}, milestones and criteria. */
export interface EditionService {
  readonly capabilities: EditionCapabilities;

  listCourses(): Promise<Course[]>;
  createCourse(actor: Actor, input: CourseInput): Promise<Course>;
  updateCourse(actor: Actor, courseId: number, input: CourseInput): Promise<Course>;

  /** Every edition of every course, newest academic year first. */
  listEditions(): Promise<Edition[]>;
  /** The editions the caller works in: a student's enrolled editions, every edition for a professor (any role may call this). */
  listMyEditions(): Promise<Edition[]>;
  /** The edition the app shows by default: the caller's newest one. */
  getActiveEdition(): Promise<Edition>;
  createEdition(actor: Actor, input: NewEditionInput): Promise<Edition>;

  /** Admin: change the academic year of an edition. */
  updateEdition(actor: Actor, editionId: number, academicYear: string): Promise<Edition>;
  /** Admin: delete an edition. 409 EDITION_NOT_EMPTY when it has enrolments or projects. */
  deleteEdition(actor: Actor, editionId: number): Promise<void>;

  /** The edition with its milestones and criteria. */
  getSettings(editionId: number): Promise<EditionSettings>;
  saveMilestone(actor: Actor, editionId: number, input: MilestoneInput): Promise<EditionSettings>;
  deleteMilestone(actor: Actor, editionId: number, milestoneId: number): Promise<EditionSettings>;
  /** Replaces the whole criteria set. Weights must add up to 100. */
  saveCriteria(actor: Actor, editionId: number, criteria: CriterionInput[], scale: GradingScale): Promise<EditionSettings>;

  /** The editions of one course side by side (any professor). Figures come from the server. */
  compareEditions(courseId: number): Promise<EditionComparisonRow[]>;
}
