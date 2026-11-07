import type { Actor } from "@/types/common/common-types";
import type {
  Course,
  CriterionInput,
  Edition,
  EditionComparison,
  EditionSettings,
  GradingScale,
  MilestoneInput,
  NewEditionInput,
} from "@/types/edition/edition-types";

export interface EditionService {
  listCourses(): Promise<Course[]>;
  listEditions(): Promise<Edition[]>;
  /** The edition all projects and students currently belong to. */
  getActiveEdition(): Promise<Edition>;
  getSettings(editionId: number): Promise<EditionSettings>;
  createEdition(actor: Actor, input: NewEditionInput): Promise<Edition>;
  saveMilestone(actor: Actor, editionId: number, input: MilestoneInput): Promise<EditionSettings>;
  deleteMilestone(actor: Actor, editionId: number, milestoneId: number): Promise<EditionSettings>;
  saveCriteria(actor: Actor, editionId: number, criteria: CriterionInput[], scale: GradingScale): Promise<EditionSettings>;
  /** Editions are isolated but comparable. */
  compare(): Promise<EditionComparison[]>;
}
