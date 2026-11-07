import type { Actor } from "@/types/common/common-types";
import type { FinalGrade, GradingSheet, ScoreMatrix } from "@/types/grading/grading-types";

export interface GradingService {
  /** Jury members (read-only for the supervisor and administrators). Other members' scores appear after they submit. */
  getSheet(actor: Actor, projectId: number): Promise<GradingSheet>;
  saveScores(actor: Actor, projectId: number, scores: ScoreMatrix): Promise<GradingSheet>;
  /** Locks the caller's sheet. When every member submitted, the project becomes GRADED. */
  submitScores(actor: Actor, projectId: number, scores: ScoreMatrix): Promise<GradingSheet>;
  getFinalGrades(actor: Actor, projectId: number): Promise<FinalGrade[]>;
}
