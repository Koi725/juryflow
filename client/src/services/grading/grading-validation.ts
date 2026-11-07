import type { PersonRef } from "@/types/common/common-types";
import type { Criterion, GradingScale } from "@/types/edition/edition-types";
import type { FieldErrors } from "@/types/common/common-types";
import type { ScoreMatrix } from "@/types/grading/grading-types";

export const cellKey = (studentId: number, criterionId: number) => `${studentId}-${criterionId}`;

/** Every filled score must be inside the scale; a complete sheet is required to submit. */
export function validateScores(
  scores: ScoreMatrix,
  students: PersonRef[],
  criteria: Criterion[],
  scale: GradingScale,
  requireComplete: boolean,
): FieldErrors {
  const errors: FieldErrors = {};
  for (const student of students) {
    for (const criterion of criteria) {
      const value = scores[student.id]?.[criterion.id];
      const key = cellKey(student.id, criterion.id);
      if (value === null || value === undefined) {
        if (requireComplete) errors[key] = "Required";
      } else if (!Number.isFinite(value) || value < scale.min || value > scale.max) {
        errors[key] = `Between ${scale.min} and ${scale.max}`;
      }
    }
  }
  if (requireComplete && Object.keys(errors).length > 0) errors.sheet = "Fill in every score before submitting";
  return errors;
}
