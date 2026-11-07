import type { Course, Criterion, Edition, EditionComparisonRow, EditionSettings, Milestone } from "@/types/edition/edition-types";

export const courseSeed: Course[] = [
  { id: 1, code: "PROJ", name: "Project course" },
  { id: 2, code: "LAB", name: "Laboratory project" },
];

export const editionSeed: Edition[] = [
  { id: 2, courseId: 1, courseCode: "PROJ", courseName: "Project course", academicYear: "2026/2027" },
  { id: 1, courseId: 1, courseCode: "PROJ", courseName: "Project course", academicYear: "2025/2026" },
];

/** The edition the whole mock data set (students, projects) belongs to. */
export const ACTIVE_EDITION_ID = 2;

export const milestoneSeed: Milestone[] = [
  { id: 1, editionId: 2, name: "Milestone 1", description: null, type: "INTERMEDIATE", deadline: "2027-03-01T23:59:00Z", position: 1 },
  { id: 2, editionId: 2, name: "Milestone 2", description: null, type: "INTERMEDIATE", deadline: "2027-05-25T23:59:00Z", position: 2 },
  { id: 3, editionId: 2, name: "Final submission", description: null, type: "FINAL", deadline: "2027-05-31T23:59:00Z", position: 3 },
  { id: 4, editionId: 1, name: "Milestone 1", description: null, type: "INTERMEDIATE", deadline: "2026-03-01T23:59:00Z", position: 1 },
  { id: 5, editionId: 1, name: "Final submission", description: null, type: "FINAL", deadline: "2026-05-31T23:59:00Z", position: 2 },
];

export const criterionSeed: Criterion[] = [
  { id: 1, editionId: 2, name: "Report quality", weight: 30, scaleMin: 0, scaleMax: 20, position: 1 },
  { id: 2, editionId: 2, name: "Technical solution", weight: 30, scaleMin: 0, scaleMax: 20, position: 2 },
  { id: 3, editionId: 2, name: "Presentation", weight: 20, scaleMin: 0, scaleMax: 20, position: 3 },
  { id: 4, editionId: 2, name: "Answers to questions", weight: 20, scaleMin: 0, scaleMax: 20, position: 4 },
  { id: 5, editionId: 1, name: "Report", weight: 50, scaleMin: 0, scaleMax: 20, position: 1 },
  { id: 6, editionId: 1, name: "Defence", weight: 50, scaleMin: 0, scaleMax: 20, position: 2 },
];

export const scaleSeed: Record<number, EditionSettings["scale"]> = {
  1: { min: 0, max: 20 },
  2: { min: 0, max: 20 },
};

const buckets = (a: number, b: number, c: number, d: number) => [
  { label: "0-9.4", count: a },
  { label: "9.5-13.4", count: b },
  { label: "13.5-16.4", count: c },
  { label: "16.5-20", count: d },
];

/** Demo figures for the comparison screen, by course id. */
export const comparisonSeed: Record<number, EditionComparisonRow[]> = {
  1: [
    {
      editionId: 2, academicYear: "2026/2027", students: 24,
      projects: { total: 7, byState: { PROPOSED: 1, UNDER_EVALUATION: 1, CHANGES_REQUESTED: 1, SUPERVISOR_ASSIGNED: 1, IN_PROGRESS: 2, FINAL_SUBMITTED: 1 } },
      approvalRate: 0.71, averageDaysToApproval: 4.5, averageFinalGrade: null, gradeDistribution: buckets(0, 0, 0, 0),
    },
    {
      editionId: 1, academicYear: "2025/2026", students: 26,
      projects: { total: 12, byState: { REJECTED: 2, CLOSED: 10 } },
      approvalRate: 0.83, averageDaysToApproval: 6.2, averageFinalGrade: 14.6, gradeDistribution: buckets(1, 4, 13, 8),
    },
  ],
};
