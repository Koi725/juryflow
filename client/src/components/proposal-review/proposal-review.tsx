"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { useActor } from "@/components/auth";
import { StatusBadge } from "@/components/status-badge";
import { Stagger } from "@/components/motion";
import { Alert, Button, Card, EmptyState, Field, KeyValue, Loading, PageHeader, Table } from "@/components/ui";
import { Notify } from "@/components/toast";
import { proposalReviewContent as c } from "@/data/proposal-review/proposal-review-content";
import { statusContent } from "@/data/status-badge/status-badge-content";
import { useAsync } from "@/hooks/use-async";
import { useNumberParam } from "@/hooks/use-query-param";
import { useServices } from "@/hooks/use-services";
import { formatDateTime } from "@/lib/format";
import { ValidationError, errorMessage } from "@/services/common/service-errors";
import { validateDecision } from "@/services/project/project-validation";
import { allowedDecisions } from "@/services/project/project-workflow";
import type { FieldErrors } from "@/types/common/common-types";
import type { ProjectDetail, ProposalDecisionKind } from "@/types/project/project-types";
import type { ProposalReviewView } from "@/types/proposal-review/proposal-review-types";
import type { UserResponse } from "@/types/user/user-types";

function DecisionForm({ project, professors, onDone }: { project: ProjectDetail; professors: UserResponse[]; onDone: () => void }) {
  const actor = useActor();
  const { projects } = useServices();
  const [decision, setDecision] = useState<ProposalDecisionKind | null>(null);
  const [comment, setComment] = useState("");
  const [supervisorId, setSupervisorId] = useState("");
  const [errors, setErrors] = useState<FieldErrors>({});
  const [failure, setFailure] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const options = allowedDecisions(project.state);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setFailure(null);
    if (!decision) {
      setErrors({ decision: c.decisionError });
      return;
    }
    const input = { decision, comment, supervisorId: supervisorId ? Number(supervisorId) : undefined };
    const found = validateDecision(input);
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      await projects.decideProposal(actor, project.id, input);
      onDone();
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else setFailure(errorMessage(error));
      setBusy(false);
    }
  };

  return (
    <form className="stack" onSubmit={submit} noValidate>
      {failure && <Alert tone="danger">{failure}</Alert>}
      <Card title={c.decisionCard}>
        <fieldset className="decision">
          <legend className="sr-only">{c.decisionCard}</legend>
          {options.map((option) => (
            <label key={option} className={decision === option ? "decision__option decision__option--active" : "decision__option"}>
              <input type="radio" name="decision" checked={decision === option} onChange={() => setDecision(option)} />
              <span>
                <strong>{c.decisions[option].label}</strong>
                <span className="decision__hint">{c.decisions[option].hint}</span>
              </span>
            </label>
          ))}
        </fieldset>
        {errors.decision && <p className="field__error" role="alert">{errors.decision}</p>}

        {decision === "APPROVE" && (
          <Field label={c.supervisorLabel} error={errors.supervisorId} required>
            {({ id, invalid }) => (
              <select id={id} className={invalid ? "input input--invalid" : "input"} value={supervisorId} onChange={(e) => setSupervisorId(e.target.value)}>
                <option value="">{c.supervisorPlaceholder}</option>
                {professors.map((p) => <option key={p.id} value={p.id}>{p.fullName}</option>)}
              </select>
            )}
          </Field>
        )}
        <Field label={c.commentLabel} hint={c.commentHint} error={errors.comment} required={decision !== null && decision !== "APPROVE"}>
          {({ id, invalid }) => (
            <textarea id={id} className={invalid ? "input input--area input--invalid" : "input input--area"} value={comment} onChange={(e) => setComment(e.target.value)} />
          )}
        </Field>
      </Card>
      <div className="form-actions">
        <Button type="submit" variant="primary" busy={busy}>{busy ? c.submitting : c.submit}</Button>
        <Button href={c.dashboardHref}>{c.cancel}</Button>
      </div>
    </form>
  );
}

export function ProposalReview() {
  const router = useRouter();
  const actor = useActor();
  const idParam = useNumberParam("id");
  const { projects, users } = useServices();
  const [message, setMessage] = useState<string | null>(null);
  const [failure, setFailure] = useState<string | null>(null);

  const view = useAsync<ProposalReviewView>(async () => {
    const pending = await projects.listByStates(actor, ["PROPOSED", "UNDER_EVALUATION"]);
    const project = idParam ? await projects.getProject(actor, idParam) : (pending[0] ?? null);
    return {
      pending,
      project,
      events: project ? await projects.listEvents(actor, project.id) : [],
      professors: await users.listProfessors(),
    };
  }, [actor.userId, idParam]);

  if (view.loading) return <Loading variant="detail" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { pending, project, events, professors } = view.data;
  if (!project) {
    return (
      <Stagger className="stack">
        <PageHeader title={c.title} />
        <EmptyState title={c.emptyTitle} illustration="inbox" action={<Button href={c.dashboardHref}>{c.cancel}</Button>}>{c.emptyBody}</EmptyState>
      </Stagger>
    );
  }

  const start = async () => {
    setFailure(null);
    try {
      await projects.startEvaluation(actor, project.id);
      setMessage(c.startedDone);
      view.reload();
    } catch (error) {
      setFailure(errorMessage(error));
    }
  };

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={project.theme} actions={<StatusBadge state={project.state} />} />
      <Notify message={message} />
      {failure && <Alert tone="danger">{failure}</Alert>}

      {pending.length > 1 && (
        <Field label={c.pickLabel}>
          {({ id }) => (
            <select id={id} className="input input--wide" value={project.id} onChange={(e) => router.push(`?id=${e.target.value}`)}>
              {pending.map((p) => <option key={p.id} value={p.id}>{p.theme}</option>)}
            </select>
          )}
        </Field>
      )}

      <div className="row">
        <Card title={c.proposalCard}>
          <KeyValue
            pairs={[
              [c.fields.theme, project.theme],
              [c.fields.group, project.members.map((m) => m.fullName).join(", ")],
              [c.fields.state, <StatusBadge key="s" state={project.state} />],
              [c.fields.summary, project.summary],
            ]}
          />
        </Card>
        <Card title={c.historyCard}>
          <Table head={c.historyColumns}>
            {events.map((event) => (
              <tr key={event.id}>
                <td>{formatDateTime(event.at)}</td>
                <td>{event.actor.fullName}</td>
                <td>{event.action}{event.comment && <div className="history__comment">{event.comment}</div>}</td>
              </tr>
            ))}
          </Table>
        </Card>
      </div>

      {project.state === "PROPOSED" && (
        <Alert tone="accent" title={c.startTitle}>
          <p>{c.startBody}</p>
          <div className="pt-3"><Button variant="primary" onClick={start}>{c.start}</Button></div>
        </Alert>
      )}
      {project.state === "UNDER_EVALUATION" && (
        <DecisionForm
          key={project.id}
          project={project}
          professors={professors}
          onDone={() => {
            setMessage(c.done);
            view.reload();
          }}
        />
      )}
      {project.state !== "PROPOSED" && project.state !== "UNDER_EVALUATION" && (
        <Alert tone="neutral" title={c.readOnlyTitle}>{c.readOnlyBody(statusContent[project.state].label)}</Alert>
      )}
    </Stagger>
  );
}
