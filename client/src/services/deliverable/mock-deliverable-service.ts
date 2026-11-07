import { requireProfessor, requireStudent } from "@/services/common/access";
import type { Clock } from "@/services/common/clock";
import type { MockUserStore } from "@/services/common/mock-user-store";
import { ConflictError, ForbiddenError, NotFoundError, ValidationError } from "@/services/common/service-errors";
import type { DeliverableService, ReviewItem } from "@/services/deliverable/deliverable-service";
import { validateComment, validateSubmission } from "@/services/deliverable/deliverable-validation";
import type { EditionService } from "@/services/edition/edition-service";
import type { MockProjectService } from "@/services/project/mock-project-service";
import type { Actor, DownloadedFile } from "@/types/common/common-types";
import type { DeliverableRow, Submission, SubmissionRecord, SubmitDeliverableInput } from "@/types/deliverable/deliverable-types";
import type { Milestone } from "@/types/edition/edition-types";

const OPEN_STATES = ["SUPERVISOR_ASSIGNED", "IN_PROGRESS"];

export class MockDeliverableService implements DeliverableService {
  private submissions: SubmissionRecord[];
  /** Ids of replaced versions: the server answers 409 SUPERSEDED when you act on one. */
  private superseded = new Set<number>();
  private nextId: number;
  /** The uploaded bytes by version id (seeded submissions get a placeholder on download). */
  private files = new Map<number, Blob>();

  constructor(
    seed: SubmissionRecord[],
    private readonly projects: MockProjectService,
    private readonly editions: EditionService,
    private readonly users: MockUserStore,
    private readonly clock: Clock,
  ) {
    this.submissions = seed.map((s) => ({ ...s, comments: s.comments.map((c) => ({ ...c })) }));
    this.nextId = Math.max(0, ...seed.map((s) => s.id)) + 1;
  }

  /** True when the project has a current submission its supervisor has not acknowledged yet. */
  hasUnacknowledged(projectId: number): boolean {
    return this.submissions.some((s) => s.projectId === projectId && s.status === "SUBMITTED");
  }

  async listForProject(actor: Actor, projectId: number): Promise<DeliverableRow[]> {
    const project = this.projects.peek(projectId);
    if (actor.role === "STUDENT" && !project.members.some((m) => m.id === actor.userId)) {
      throw new ForbiddenError("You are not a member of this project");
    }
    const { milestones } = await this.editions.getSettings(project.editionId);
    return milestones.map((milestone) => {
      const record = this.submissions.find((s) => s.projectId === projectId && s.milestoneId === milestone.id);
      return { milestone, submission: record ? this.toSubmission(record) : null };
    });
  }

  async submit(actor: Actor, input: SubmitDeliverableInput): Promise<Submission> {
    requireStudent(actor);
    const project = this.projects.peek(input.projectId);
    if (!project.members.some((m) => m.id === actor.userId)) throw new ForbiddenError("You are not a member of this project");

    const errors = validateSubmission({ fileName: input.file?.name ?? "", fileSizeKb: (input.file?.size ?? 0) / 1024, notes: input.notes });
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    const milestone = await this.milestoneOf(project.editionId, input.milestoneId);
    if (!OPEN_STATES.includes(project.state)) throw new ConflictError("This project is not open for submissions", "PROJECT_NOT_OPEN");

    const now = this.clock.now();
    const afterDeadline = now.getTime() > new Date(milestone.deadline).getTime();
    if (milestone.type === "FINAL" && afterDeadline) throw new ConflictError("The deadline for the final submission has passed", "FINAL_DEADLINE_PASSED");

    const existing = this.submissions.find((s) => s.projectId === project.id && s.milestoneId === milestone.id);
    if (existing?.status === "ACKNOWLEDGED") throw new ConflictError("This deliverable was already acknowledged", "ALREADY_ACKNOWLEDGED");

    if (existing) this.superseded.add(existing.id);
    const record: SubmissionRecord = {
      id: this.nextId++,
      projectId: project.id,
      milestoneId: milestone.id,
      submittedAt: now.toISOString(),
      submittedById: actor.userId,
      version: (existing?.version ?? 0) + 1,
      fileName: input.file.name,
      fileSizeKb: Math.max(1, Math.ceil(input.file.size / 1024)),
      sizeBytes: input.file.size,
      contentType: input.file.type || (input.file.name.toLowerCase().endsWith(".zip") ? "application/zip" : "application/pdf"),
      sha256: "0".repeat(64),
      notes: input.notes.trim(),
      status: "SUBMITTED",
      late: afterDeadline,
      comments: existing?.comments ?? [],
    };
    this.submissions = [...this.submissions.filter((s) => s !== existing), record];
    this.files.set(record.id, input.file);

    this.advanceProject(actor, project.state, project.id, milestone, existing !== undefined);
    return this.toSubmission(record);
  }

  async download(actor: Actor, submissionId: number): Promise<DownloadedFile> {
    const record = this.submissions.find((s) => s.id === submissionId);
    if (!record) throw new NotFoundError("Submission not found");
    const project = this.projects.peek(record.projectId);
    const allowed = actor.role === "STUDENT" ? project.members.some((m) => m.id === actor.userId) : true;
    if (!allowed) throw new ForbiddenError("You are not a member of this project");
    const blob = this.files.get(record.id) ?? new Blob([`Demo file ${record.fileName}`], { type: record.contentType });
    return { blob, fileName: record.fileName };
  }

  async listAwaitingReview(actor: Actor): Promise<ReviewItem[]> {
    requireProfessor(actor);
    const items: ReviewItem[] = [];
    for (const record of this.submissions.filter((s) => s.status === "SUBMITTED")) {
      const project = this.projects.peek(record.projectId);
      if (project.supervisor?.id === actor.userId) items.push(await this.reviewItem(record));
    }
    return items;
  }

  async getForReview(actor: Actor, submissionId: number): Promise<ReviewItem> {
    return this.reviewItem(this.supervisedRecord(actor, submissionId));
  }

  async acknowledge(actor: Actor, submissionId: number): Promise<Submission> {
    const record = this.supervisedRecord(actor, submissionId);
    if (record.status === "ACKNOWLEDGED") throw new ConflictError("This deliverable was already acknowledged", "ALREADY_ACKNOWLEDGED");

    const milestone = await this.milestoneOf(this.projects.peek(record.projectId).editionId, record.milestoneId);
    record.status = "ACKNOWLEDGED";
    this.projects.recordAction(actor.userId, record.projectId, `Acknowledged ${milestone.name}`);
    return this.toSubmission(record);
  }

  async comment(actor: Actor, submissionId: number, text: string): Promise<Submission> {
    const record = this.supervisedRecord(actor, submissionId);
    const errors = validateComment(text);
    if (Object.keys(errors).length > 0) throw new ValidationError(errors);

    const milestone = await this.milestoneOf(this.projects.peek(record.projectId).editionId, record.milestoneId);
    record.comments.push({
      id: Math.max(0, ...this.submissions.flatMap((s) => s.comments.map((c) => c.id))) + 1,
      authorId: actor.userId,
      at: this.clock.now().toISOString(),
      text: text.trim(),
    });
    this.projects.recordAction(actor.userId, record.projectId, `Commented on ${milestone.name}`, text.trim());
    return this.toSubmission(record);
  }

  // ---- internals --------------------------------------------------------------------------

  /** First submission starts the work; the final one hands the project over for the defence. */
  private advanceProject(actor: Actor, state: string, projectId: number, milestone: Milestone, replaced: boolean): void {
    const verb = replaced ? "Replaced" : "Submitted";
    const action = `${verb} ${milestone.name}`;
    if (milestone.type === "FINAL") {
      if (state === "SUPERVISOR_ASSIGNED") this.projects.applyTransition(actor, projectId, "IN_PROGRESS", "Started project work");
      this.projects.applyTransition(actor, projectId, "FINAL_SUBMITTED", action);
    } else if (state === "SUPERVISOR_ASSIGNED") {
      this.projects.applyTransition(actor, projectId, "IN_PROGRESS", action);
    } else {
      this.projects.recordAction(actor.userId, projectId, action);
    }
  }

  private supervisedRecord(actor: Actor, submissionId: number): SubmissionRecord {
    requireProfessor(actor);
    if (this.superseded.has(submissionId)) throw new ConflictError("The file was replaced by a newer version", "SUPERSEDED");
    const record = this.submissions.find((s) => s.id === submissionId);
    if (!record) throw new NotFoundError("Submission not found");
    if (this.projects.peek(record.projectId).supervisor?.id !== actor.userId) {
      throw new ForbiddenError("Only the supervisor can review this deliverable");
    }
    return record;
  }

  private async reviewItem(record: SubmissionRecord): Promise<ReviewItem> {
    const project = this.projects.peek(record.projectId);
    return { project, milestone: await this.milestoneOf(project.editionId, record.milestoneId), submission: this.toSubmission(record) };
  }

  private async milestoneOf(editionId: number, milestoneId: number): Promise<Milestone> {
    const milestone = (await this.editions.getSettings(editionId)).milestones.find((m) => m.id === milestoneId);
    if (!milestone) throw new NotFoundError("Milestone not found");
    return milestone;
  }

  private toSubmission(record: SubmissionRecord): Submission {
    return {
      id: record.id,
      projectId: record.projectId,
      milestoneId: record.milestoneId,
      version: record.version,
      submittedAt: record.submittedAt,
      submittedBy: this.users.personRef(record.submittedById),
      fileName: record.fileName,
      fileSizeKb: record.fileSizeKb,
      sizeBytes: record.sizeBytes,
      contentType: record.contentType,
      sha256: record.sha256,
      notes: record.notes,
      status: record.status,
      late: record.late,
      comments: record.comments.map((c) => ({ id: c.id, author: this.users.personRef(c.authorId), at: c.at, text: c.text })),
    };
  }
}
