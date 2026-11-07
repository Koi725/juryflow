import type { Actor } from "@/types/common/common-types";
import type { DeliverableRow, Submission, SubmitDeliverableInput } from "@/types/deliverable/deliverable-types";
import type { Milestone } from "@/types/edition/edition-types";
import type { ProjectDetail } from "@/types/project/project-types";

export type ReviewItem = {
  project: ProjectDetail;
  milestone: Milestone;
  submission: Submission;
};

export interface DeliverableService {
  /** One row per milestone of the project's edition. */
  listForProject(actor: Actor, projectId: number): Promise<DeliverableRow[]>;
  /** Students submit (or replace, until acknowledged) the deliverable of a milestone. */
  submit(actor: Actor, input: SubmitDeliverableInput): Promise<Submission>;

  /** Supervisor: submissions of supervised projects that were not acknowledged yet. */
  listAwaitingReview(actor: Actor): Promise<ReviewItem[]>;
  getForReview(actor: Actor, submissionId: number): Promise<ReviewItem>;
  acknowledge(actor: Actor, submissionId: number): Promise<Submission>;
  comment(actor: Actor, submissionId: number, text: string): Promise<Submission>;
}
