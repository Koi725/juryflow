import type { PersonRef } from "@/types/common/common-types";
import type { Milestone } from "@/types/edition/edition-types";

export type SubmissionStatus = "SUBMITTED" | "ACKNOWLEDGED";

export type DeliverableComment = {
  id: number;
  author: PersonRef;
  at: string;
  text: string;
};

export type Submission = {
  id: number;
  projectId: number;
  milestoneId: number;
  /** Counts the uploads of this milestone: replacing the file makes a new version (and a new id). */
  version: number;
  submittedAt: string;
  submittedBy: PersonRef;
  fileName: string;
  fileSizeKb: number;
  sizeBytes: number;
  contentType: string;
  sha256: string;
  notes: string;
  status: SubmissionStatus;
  late: boolean;
  comments: DeliverableComment[];
};

/** One row per milestone of the edition, with the submission if there is one. */
export type DeliverableRow = {
  milestone: Milestone;
  submission: Submission | null;
};

export type SubmitDeliverableInput = {
  projectId: number;
  milestoneId: number;
  /** The real file (.pdf or .zip), uploaded as multipart. */
  file: File;
  notes: string;
};

export type SubmissionRecord = {
  id: number;
  projectId: number;
  milestoneId: number;
  submittedAt: string;
  submittedById: number;
  version: number;
  fileName: string;
  fileSizeKb: number;
  sizeBytes: number;
  contentType: string;
  sha256: string;
  notes: string;
  status: SubmissionStatus;
  late: boolean;
  comments: { id: number; authorId: number; at: string; text: string }[];
};
