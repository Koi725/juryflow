import type { PersonRef } from "@/types/common/common-types";
import type { Criterion } from "@/types/edition/edition-types";
import type { FinalGrade, ScoreMatrix } from "@/types/grading/grading-types";

/**
 * Edition formula (WEIGHTED_AVERAGE_THEN_MEAN), as the server computes it:
 *   each score is normalised to the fixed 0-20 grade scale using its criterion's own scale
 *   member grade = sum(normalised_i * weight_i) / sum(weight_i)      per jury member and student
 *   final grade  = mean of the member grades across jury members
 * Identical to the plain weighted average when every criterion uses 0-20.
 */
export const GRADE_SCALE = { min: 0, max: 20 } as const;

function normalise(criterion: Criterion, score: number): number {
  const span = criterion.scaleMax - criterion.scaleMin;
  return span <= 0 ? 0 : ((score - criterion.scaleMin) / span) * (GRADE_SCALE.max - GRADE_SCALE.min) + GRADE_SCALE.min;
}

export function weightedAverage(criteria: Criterion[], scores: Record<number, number | null> | undefined): number | null {
  if (!scores || criteria.length === 0) return null;
  let weighted = 0;
  let totalWeight = 0;
  for (const criterion of criteria) {
    const score = scores[criterion.id];
    if (score === null || score === undefined || Number.isNaN(score)) return null;
    weighted += normalise(criterion, score) * criterion.weight;
    totalWeight += criterion.weight;
  }
  return totalWeight === 0 ? null : weighted / totalWeight;
}

export function mean(values: (number | null)[]): number | null {
  const present = values.filter((value): value is number => value !== null);
  return present.length === 0 ? null : present.reduce((sum, value) => sum + value, 0) / present.length;
}

export function finalGrades(criteria: Criterion[], students: PersonRef[], memberScores: (ScoreMatrix | null)[]): FinalGrade[] {
  return students.map((student) => {
    const memberGrades = memberScores.map((scores) => (scores ? weightedAverage(criteria, scores[student.id]) : null));
    return { student, memberGrades, finalGrade: mean(memberGrades) };
  });
}

export function formatGrade(value: number | null, decimals = 1): string {
  return value === null ? "-" : value.toFixed(decimals);
}
