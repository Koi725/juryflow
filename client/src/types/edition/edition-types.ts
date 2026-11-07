/** Course and Edition mirror the backend entities (no DTOs exist yet). */
export type Course = {
  id: number;
  code: string;
  name: string;
};

export type Edition = {
  id: number;
  course: Course;
  academicYear: string;
};

export type MilestoneType = "INTERMEDIATE" | "FINAL";

export type Milestone = {
  id: number;
  editionId: number;
  name: string;
  type: MilestoneType;
  /** ISO instant. */
  deadline: string;
};

export type MilestoneInput = {
  id?: number;
  name: string;
  type: MilestoneType;
  deadline: string;
};

export type Criterion = {
  id: number;
  editionId: number;
  name: string;
  /** Percent; all criteria of an edition add up to 100. */
  weight: number;
};

export type CriterionInput = {
  id?: number;
  name: string;
  weight: number;
};

export type GradingScale = {
  min: number;
  max: number;
};

export type EditionSettings = {
  edition: Edition;
  milestones: Milestone[];
  criteria: Criterion[];
  scale: GradingScale;
  /** Only one formula exists: weighted average per jury member, then mean across members. */
  formula: "WEIGHTED_AVERAGE_THEN_MEAN";
};

export type EditionComparison = {
  edition: Edition;
  projects: number;
  closed: number;
  averageFinalGrade: number | null;
};

export type NewEditionInput = {
  courseId: number;
  academicYear: string;
};
