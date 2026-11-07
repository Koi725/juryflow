import type { PersonRef } from "@/types/common/common-types";
import type { Criterion, GradingScale } from "@/types/edition/edition-types";
import type { WorkflowState } from "@/types/project/project-types";

/** studentId -> criterionId -> score (null while not filled in). */
export type ScoreMatrix = Record<number, Record<number, number | null>>;

export type MemberScores = {
  member: PersonRef;
  submitted: boolean;
  /** Visible only for the caller and for members who already submitted. */
  scores: ScoreMatrix | null;
};

export type FinalGrade = {
  student: PersonRef;
  /** Weighted average per jury member (null until that member's sheet is complete). */
  memberGrades: (number | null)[];
  /** Mean of the member grades, null while none is available. */
  finalGrade: number | null;
};

export type GradingSheet = {
  projectId: number;
  projectTitle: string;
  projectState: WorkflowState;
  criteria: Criterion[];
  scale: GradingScale;
  students: PersonRef[];
  members: MemberScores[];
  callerId: number;
  /** True when every jury member submitted; finals are then official. */
  complete: boolean;
};

export type ScoreRecord = {
  projectId: number;
  memberId: number;
  submitted: boolean;
  scores: ScoreMatrix;
};
