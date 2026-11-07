import type { PersonRef } from "@/types/common/common-types";
import type { Criterion } from "@/types/edition/edition-types";
import type { FieldErrors } from "@/types/common/common-types";
import type { ScoreMatrix } from "@/types/grading/grading-types";

export const cellKey = (studentId: number, criterionId: number) => `${studentId}-${criterionId}`;

/** Every filled score must be inside its criterion's scale; a complete sheet is required to submit. */
export function validateScores(
  scores: ScoreMatrix,
  students: PersonRef[],
  criteria: Criterion[],
  requireComplete: boolean,
): FieldErrors {
  const errors: FieldErrors = {};
  for (const student of students) {
    for (const criterion of criteria) {
      const value = scores[student.id]?.[criterion.id];
      const key = cellKey(student.id, criterion.id);
      if (value === null || value === undefined) {
        if (requireComplete) errors[key] = "Required";
      } else if (!Number.isFinite(value) || value < criterion.scaleMin || value > criterion.scaleMax) {
        errors[key] = `Between ${criterion.scaleMin} and ${criterion.scaleMax}`;
      }
    }
  }
  if (requireComplete && Object.keys(errors).length > 0) errors.sheet = "Fill in every score before submitting";
  return errors;
}
