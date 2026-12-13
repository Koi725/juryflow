"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { useActor } from "@/components/auth";
import { Stagger } from "@/components/motion";
import { Alert, Badge, Button, Card, EmptyState, Field, KeyValue, Loading, PageHeader } from "@/components/ui";
import { Notify } from "@/components/toast";
import { deliverableStatusContent } from "@/data/deliverable/deliverable-content";
import { deliverableReviewContent as c } from "@/data/deliverable-review/deliverable-review-content";
import { useAsync } from "@/hooks/use-async";
import { useNumberParam } from "@/hooks/use-query-param";
import { useServices } from "@/hooks/use-services";
import { formatDate, formatDateTime, formatFileSize } from "@/lib/format";
import { saveFile } from "@/lib/save-file";
import { ValidationError, errorMessage } from "@/services/common/service-errors";
import { deliverableStatus } from "@/services/deliverable/deliverable-status";
import { validateComment } from "@/services/deliverable/deliverable-validation";
import type { DeliverableReviewView } from "@/types/deliverable-review/deliverable-review-types";

export function DeliverableReview() {
  const router = useRouter();
  const actor = useActor();
  const submissionParam = useNumberParam("submission");
  const { deliverables, clock } = useServices();
  const [comment, setComment] = useState("");
  const [error, setError] = useState<string | undefined>();
  const [failure, setFailure] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  const view = useAsync<DeliverableReviewView>(async () => {
    const awaiting = await deliverables.listAwaitingReview(actor);
    const item = submissionParam ? await deliverables.getForReview(actor, submissionParam) : (awaiting[0] ?? null);
    return { awaiting, item };
  }, [actor.userId, submissionParam]);

  if (view.loading) return <Loading variant="detail" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { awaiting, item } = view.data;
  if (!item) {
    return (
      <Stagger className="stack">
        <PageHeader title={c.title} />
        <EmptyState title={c.emptyTitle} illustration="inbox" action={<Button href={c.dashboardHref}>{c.back}</Button>}>{c.emptyBody}</EmptyState>
      </Stagger>
    );
  }

  const { project, milestone, submission } = item;
  const status = deliverableStatusContent[deliverableStatus({ milestone, submission }, clock.now())];
  const locked = submission.status === "ACKNOWLEDGED";

  const run = async (action: () => Promise<unknown>, done: string, clear = false) => {
    setFailure(null);
    setMessage(null);
    try {
      await action();
      setMessage(done);
      if (clear) setComment("");
      view.reload();
    } catch (e) {
      if (e instanceof ValidationError) setError(e.fieldErrors.comment);
      else setFailure(errorMessage(e));
    }
  };

  const sendComment = () => {
    const found = validateComment(comment);
    setError(found.comment);
    if (!found.comment) void run(() => deliverables.comment(actor, submission.id, comment), c.commentSent, true);
  };

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={`${project.theme} - ${milestone.name}`} actions={<Badge tone={status.tone}>{status.label}</Badge>} />
      <Notify message={message} />
      {failure && <Alert tone="danger">{failure}</Alert>}

      {awaiting.length > 1 && (
        <Field label={c.pickLabel}>
          {({ id }) => (
            <select id={id} className="input input--wide" value={submission.id} onChange={(e) => router.push(`?submission=${e.target.value}`)}>
              {awaiting.map((a) => <option key={a.submission.id} value={a.submission.id}>{c.pickOption(a.project.theme, a.milestone.name)}</option>)}
            </select>
          )}
        </Field>
      )}

      <div className="row">
        <Card title={c.submissionCard}>
          <KeyValue
            pairs={[
              [c.fields.group, project.members.map((m) => m.fullName).join(", ")],
              [c.fields.milestone, milestone.name],
              [c.fields.deadline, formatDate(milestone.deadline)],
              [c.fields.submitted, <span key="s">{formatDateTime(submission.submittedAt)} ({submission.late ? c.late : c.onTime})</span>],
              [c.fields.file, c.fileText(`${submission.fileName} (v${submission.version})`, formatFileSize(submission.fileSizeKb))],
            ]}
          />
        </Card>
        <Card title={c.notesCard}>
          <p>{submission.notes || c.noNotes}</p>
        </Card>
      </div>

      <div className="form-actions">
        <Button onClick={() => run(async () => { await saveFile(await deliverables.download(actor, submission.id)); }, c.downloaded)}>{c.download}</Button>
      </div>

      <Card title={c.commentsCard}>
        {submission.comments.length === 0 ? (
          <p>{c.noComments}</p>
        ) : (
          <ul className="comments">
            {submission.comments.map((entry) => (
              <li key={entry.id} className="comments__item">
                <p>{entry.text}</p>
                <span className="comments__meta">{entry.author.fullName} · {formatDate(entry.at)}</span>
              </li>
            ))}
          </ul>
        )}
      </Card>

      {locked ? (
        <Alert tone="neutral">{c.closedNote}</Alert>
      ) : (
        <>
          <Card title={c.feedbackCard}>
            <Field label={c.commentLabel} hint={c.commentHint} error={error}>
              {({ id, invalid }) => (
                <textarea id={id} className={invalid ? "input input--area input--invalid" : "input input--area"} value={comment} onChange={(e) => setComment(e.target.value)} />
              )}
            </Field>
          </Card>
          <div className="form-actions">
            <Button variant="primary" onClick={() => run(() => deliverables.acknowledge(actor, submission.id), c.acknowledged)}>{c.acknowledge}</Button>
            <Button onClick={sendComment}>{c.sendComment}</Button>
            <Button variant="ghost" href={c.dashboardHref}>{c.back}</Button>
          </div>
        </>
      )}
    </Stagger>
  );
}
