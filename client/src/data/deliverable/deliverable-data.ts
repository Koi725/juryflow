import type { SubmissionRecord } from "@/types/deliverable/deliverable-types";

export const submissionSeed: SubmissionRecord[] = [
  {
    id: 1, projectId: 1, milestoneId: 1, submittedAt: "2026-02-27T18:10:00Z", submittedById: 11,
    fileName: "milestone-1.pdf", fileSizeKb: 1840, notes: "First version of the architecture and the sensor choice.",
    status: "ACKNOWLEDGED", late: false,
    comments: [{ id: 1, authorId: 2, at: "2026-03-05T11:00:00Z", text: "Please detail the data model." }],
  },
  {
    id: 2, projectId: 4, milestoneId: 1, submittedAt: "2026-02-28T20:00:00Z", submittedById: 19,
    fileName: "energy-milestone-1.pdf", fileSizeKb: 2310, notes: "Data model and first API sketch.",
    status: "SUBMITTED", late: false, comments: [],
  },
  {
    id: 3, projectId: 5, milestoneId: 3, submittedAt: "2026-05-18T17:00:00Z", submittedById: 21,
    fileName: "lab-inventory-final.zip", fileSizeKb: 8420, notes: "Final report and source code.",
    status: "SUBMITTED", late: false, comments: [],
  },
];
