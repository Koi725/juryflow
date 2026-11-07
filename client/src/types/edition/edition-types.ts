/** Mirrors the backend CourseResponse / CourseRequest records. */
export type Course = {
  id: number;
  code: string;
  name: string;
};

export type CourseInput = {
  code: string;
  name: string;
};

/** Mirrors the backend EditionResponse record. */
export type Edition = {
  id: number;
  courseId: number;
  courseCode: string;
  courseName: string;
  /** For example "2026/2027". */
  academicYear: string;
};

export type MilestoneType = "INTERMEDIATE" | "FINAL";

/**
 * Mirrors the backend MilestoneResponse record.
 * `type` is a client-side extra: the server has no final-submission flag yet, so against the API it is always INTERMEDIATE.
 */
export type Milestone = {
  id: number;
  editionId: number;
  name: string;
  description: string | null;
  /** ISO instant. */
  deadline: string;
  position: number;
  type: MilestoneType;
};

export type MilestoneInput = {
  id?: number;
  name: string;
  description?: string;
  type: MilestoneType;
  deadline: string;
};

/** Mirrors the backend CriterionResponse record (BigDecimal values arrive as JSON numbers). */
export type Criterion = {
  id: number;
  editionId: number;
  name: string;
  /** Percent; all criteria of an edition add up to 100. */
  weight: number;
  scaleMin: number;
  scaleMax: number;
  position: number;
};

export type CriterionInput = {
  id?: number;
  name: string;
  weight: number;
};

/** One scale for the whole edition; the API stores it on every criterion. */
export type GradingScale = {
  min: number;
  max: number;
};

export type EditionSettings = {
  edition: Edition;
  milestones: Milestone[];
  criteria: Criterion[];
  /** Mirrors CriteriaResponse.totalWeight / complete. */
  totalWeight: number;
  complete: boolean;
  /** True once a jury sheet of the edition was submitted: the criteria can no longer be changed. */
  locked: boolean;
  scale: GradingScale;
  /** Only one formula exists: weighted average per jury member, then mean across members. */
  formula: "WEIGHTED_AVERAGE_THEN_MEAN";
};

export type NewEditionInput = {
  courseId: number;
  academicYear: string;
};

/** What the active data source can do. */
export type EditionCapabilities = {
  milestoneType: boolean;
};

/** A projects-by-state count: keys are workflow states. */
export type StateCounts = Record<string, number>;

export type GradeBucket = {
  /** For example "13.5-16.4". */
  label: string;
  count: number;
};

/** One edition in a comparison (GET /api/courses/{courseId}/editions/comparison). */
export type EditionComparisonRow = {
  editionId: number;
  academicYear: string;
  students: number;
  projects: { total: number; byState: StateCounts };
  /** 0 to 1. */
  approvalRate: number;
  averageDaysToApproval: number | null;
  averageFinalGrade: number | null;
  gradeDistribution: GradeBucket[];
};
