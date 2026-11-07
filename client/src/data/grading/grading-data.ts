import type { ScoreRecord } from "@/types/grading/grading-types";

/** Scores of project 7 (defended). Marta and Rui submitted, Carlos has not started. */
export const scoreSeed: ScoreRecord[] = [
  { projectId: 7, memberId: 1, submitted: true, scores: { 25: { 1: 16, 2: 15, 3: 14, 4: 15 }, 26: { 1: 13, 2: 14, 3: 15, 4: 12 } } },
  { projectId: 7, memberId: 3, submitted: true, scores: { 25: { 1: 17, 2: 16, 3: 15, 4: 16 }, 26: { 1: 12, 2: 13, 3: 14, 4: 13 } } },
];
