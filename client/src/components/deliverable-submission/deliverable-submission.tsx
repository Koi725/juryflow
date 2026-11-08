"use client";

import { useState, type FormEvent } from "react";
import { useActor } from "@/components/auth";
import { Stagger } from "@/components/motion";
import { UploadProgress } from "./upload-progress";
import { Alert, Badge, Button, Card, EmptyState, Field, KeyValue, Loading, PageHeader, Table } from "@/components/ui";
import { Notify } from "@/components/toast";
import { deliverableStatusContent, milestoneTypeLabels } from "@/data/deliverable/deliverable-content";
import { deliverableSubmissionContent as c } from "@/data/deliverable-submission/deliverable-submission-content";
import { useAsync } from "@/hooks/use-async";
import { useNumberParam } from "@/hooks/use-query-param";
import { useServices } from "@/hooks/use-services";
import { saveFile } from "@/lib/save-file";
import { daysBetween, formatDate, formatDateTime, formatFileSize } from "@/lib/format";
import { ValidationError, errorMessage } from "@/services/common/service-errors";
import { deliverableStatus, submitBlock } from "@/services/deliverable/deliverable-status";
import { validateSubmission } from "@/services/deliverable/deliverable-validation";
import type { FieldErrors } from "@/types/common/common-types";
import type { DeliverableSubmissionView } from "@/types/deliverable-submission/deliverable-submission-types";

export function DeliverableSubmission() {
  const actor = useActor();
  const milestoneParam = useNumberParam("milestone");
  const { projects, deliverables, clock } = useServices();
  const [downloadFailure, setDownloadFailure] = useState<string | null>(null);
  const [chosen, setChosen] = useState<File | null>(null);
  const [notes, setNotes] = useState("");
  const [errors, setErrors] = useState<FieldErrors>({});
  const [failure, setFailure] = useState<string | null>(null);
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);
  const [selected, setSelected] = useState<number | null>(null);

  const view = useAsync<DeliverableSubmissionView | null>(async () => {
    const project = await projects.getMyProject(actor);
    return project ? { project, rows: await deliverables.listForProject(actor, project.id) } : null;
  }, [actor.userId]);

  if (view.loading) return <Loading variant="form" />;
  if (view.error) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;
  if (!view.data) {
    return (
      <Stagger className="stack">
        <PageHeader title={c.title} />
        <EmptyState title={c.noProjectTitle} illustration="document" action={<Button variant="primary" href={c.proposalHref}>{c.noProjectAction}</Button>}>
          {c.noProjectWhy}
        </EmptyState>
      </Stagger>
    );
  }

  const { project, rows } = view.data;
  const now = clock.now();
  const defaultRow = rows.find((r) => r.submission?.status !== "ACKNOWLEDGED" && new Date(r.milestone.deadline) >= now) ?? rows[0];
  const chosenId = selected ?? milestoneParam ?? defaultRow?.milestone.id;
  const row = rows.find((r) => r.milestone.id === chosenId) ?? defaultRow;
  if (!row) return <Alert tone="warning">{c.loadError}</Alert>;

  const block = submitBlock(project.state, row, now);
  const status = deliverableStatusContent[deliverableStatus(row, now)];

  const download = async (submissionId: number) => {
    setDownloadFailure(null);
    try {
      await saveFile(await deliverables.download(actor, submissionId));
    } catch (error) {
      setDownloadFailure(errorMessage(error));
    }
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setFailure(null);
    setDone(false);
    const found = validateSubmission({ fileName: chosen?.name ?? "", fileSizeKb: (chosen?.size ?? 0) / 1024, notes });
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    if (!chosen) return;

    setBusy(true);
    try {
      await deliverables.submit(actor, { projectId: project.id, milestoneId: row.milestone.id, file: chosen, notes });
      setDone(true);
      setChosen(null);
      setNotes("");
      view.reload();
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else setFailure(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={`${row.milestone.name} - ${project.theme}`} />
      <Notify message={done ? c.success : null} />

      <div className="row">
        <Card title={c.milestoneCard}>
          <Field label={c.milestoneSelect} info={c.finalInfo}>
            {({ id }) => (
              <select id={id} className="input" value={row.milestone.id} onChange={(e) => { setSelected(Number(e.target.value)); setDone(false); setErrors({}); }}>
                {rows.map((r) => <option key={r.milestone.id} value={r.milestone.id}>{r.milestone.name}</option>)}
              </select>
            )}
          </Field>
          <KeyValue
            pairs={[
              [c.fields.type, milestoneTypeLabels[row.milestone.type]],
              [c.fields.deadline, formatDateTime(row.milestone.deadline)],
              [c.fields.timeLeft, c.timeLeft(daysBetween(now.toISOString(), row.milestone.deadline))],
              [c.fields.status, <Badge key="s" tone={status.tone}>{status.label}</Badge>],
            ]}
          />
        </Card>
        <Card title={c.comments}>
          {row.submission && row.submission.comments.length > 0 ? (
            <ul className="comments">
              {row.submission.comments.map((comment) => (
                <li key={comment.id} className="comments__item">
                  <p>{comment.text}</p>
                  <span className="comments__meta">{comment.author.fullName} · {formatDate(comment.at)}</span>
                </li>
              ))}
            </ul>
          ) : (
            <p>{c.noComments}</p>
          )}
        </Card>
      </div>

      {row.submission && (
        <Card title={c.previous}>
          {downloadFailure && <Alert tone="danger">{downloadFailure}</Alert>}
          <Table head={c.previousColumns}>
            <tr>
              <td>
                <button type="button" className="link link--button" onClick={() => void download(row.submission!.id)}>
                  {row.submission.fileName}
                </button>
              </td>
              <td>{c.version(row.submission.version)}</td>
              <td>{formatFileSize(row.submission.fileSizeKb)}</td>
              <td>{formatDateTime(row.submission.submittedAt)}</td>
              <td><Badge tone={status.tone}>{status.label}</Badge></td>
            </tr>
          </Table>
        </Card>
      )}

      {block ? (
        <Alert tone="warning">{c.blocked[block]}</Alert>
      ) : (
        <form className="stack" onSubmit={submit} noValidate>
          {failure && <Alert tone="danger">{failure}</Alert>}
          <Card title={c.formCard}>
            <Field label={c.file} hint={chosen ? c.fileChosen(chosen.name, formatFileSize(Math.max(1, Math.ceil(chosen.size / 1024)))) : c.fileHint} error={errors.file} required>
              {({ id, invalid }) => (
                <input
                  id={id}
                  type="file"
                  accept=".pdf,.zip"
                  className={invalid ? "input input--invalid" : "input"}
                  onChange={(e) => {
                    setChosen(e.target.files?.[0] ?? null);
                  }}
                />
              )}
            </Field>
            <Field label={c.notes} hint={c.notesHint} error={errors.notes}>
              {({ id, invalid }) => (
                <textarea id={id} className={invalid ? "input input--area input--invalid" : "input input--area"} value={notes} onChange={(e) => setNotes(e.target.value)} />
              )}
            </Field>
            {busy && chosen && <UploadProgress fileName={chosen.name} />}
          </Card>
          <Alert tone="neutral">{c.rules}</Alert>
          <div className="form-actions">
            <Button type="submit" variant="primary" busy={busy}>
              {busy ? c.submitting : row.submission ? c.replace : c.submit}
            </Button>
            <Button href={c.backHref}>{c.cancel}</Button>
          </div>
        </form>
      )}
    </Stagger>
  );
}
