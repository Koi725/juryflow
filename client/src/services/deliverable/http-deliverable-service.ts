import type { HttpClient } from "@/services/common/http-client";
import type { DeliverableService, ReviewItem } from "@/services/deliverable/deliverable-service";
import type { Actor, DownloadedFile } from "@/types/common/common-types";
import type { DeliverableRow, Submission, SubmitDeliverableInput } from "@/types/deliverable/deliverable-types";

/** Deliverables from /api/projects/{id}/deliverables and /api/deliverables/*: real multipart upload and download. */
export class HttpDeliverableService implements DeliverableService {
  constructor(private readonly http: HttpClient) {}

  listForProject(_actor: Actor, projectId: number): Promise<DeliverableRow[]> {
    return this.http.get<DeliverableRow[]>(`/api/projects/${projectId}/deliverables`);
  }

  submit(_actor: Actor, input: SubmitDeliverableInput): Promise<Submission> {
    const form = new FormData();
    form.append("file", input.file, input.file.name);
    form.append("milestoneId", String(input.milestoneId));
    if (input.notes.trim()) form.append("notes", input.notes.trim());
    return this.http.post<Submission>(`/api/projects/${input.projectId}/deliverables`, { form });
  }

  download(_actor: Actor, submissionId: number): Promise<DownloadedFile> {
    return this.http.download(`/api/deliverables/${submissionId}/download`, `deliverable-${submissionId}`);
  }

  listAwaitingReview(_actor: Actor): Promise<ReviewItem[]> {
    return this.http.get<ReviewItem[]>("/api/deliverables/awaiting-review");
  }

  getForReview(_actor: Actor, submissionId: number): Promise<ReviewItem> {
    return this.http.get<ReviewItem>(`/api/deliverables/${submissionId}/review`);
  }

  acknowledge(_actor: Actor, submissionId: number): Promise<Submission> {
    return this.http.post<Submission>(`/api/deliverables/${submissionId}/acknowledge`);
  }

  comment(_actor: Actor, submissionId: number, text: string): Promise<Submission> {
    return this.http.post<Submission>(`/api/deliverables/${submissionId}/comments`, { json: { text: text.trim() } });
  }
}
