"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { useActor } from "@/components/auth";
import { Stagger } from "@/components/motion";
import { Alert, Button, Card, EmptyState, Field, Loading, PageHeader, Table } from "@/components/ui";
import { proposalFormContent as c } from "@/data/proposal-form/proposal-form-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { ValidationError, errorMessage } from "@/services/common/service-errors";
import { SUMMARY_MAX, THEME_MAX, validateProposal } from "@/services/project/project-validation";
import type { FieldErrors } from "@/types/common/common-types";
import type { ProjectDetail } from "@/types/project/project-types";
import type { ProposalFormView } from "@/types/proposal-form/proposal-form-types";
import type { Student } from "@/types/student/student-types";

type EditorProps = {
  authorId: number;
  editionId: number;
  existing: ProjectDetail | null;
  candidates: Student[];
};

function ProposalEditor({ authorId, editionId, existing, candidates }: EditorProps) {
  const router = useRouter();
  const actor = useActor();
  const { projects } = useServices();
  const [theme, setTheme] = useState(existing?.theme ?? "");
  const [summary, setSummary] = useState(existing?.summary ?? "");
  const [memberIds, setMemberIds] = useState<number[]>(existing ? existing.members.map((m) => m.id) : [authorId]);
  const [toAdd, setToAdd] = useState("");
  const [errors, setErrors] = useState<FieldErrors>({});
  const [failure, setFailure] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const byId = new Map(candidates.map((s) => [s.id, s]));
  const selectable = candidates.filter((s) => !memberIds.includes(s.id));
  const editing = existing !== null;

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setFailure(null);
    const input = { editionId: existing?.editionId ?? editionId, theme, summary, memberIds };
    const found = validateProposal(input);
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      if (existing) await projects.resubmitProposal(actor, existing.id, input);
      else await projects.createProposal(actor, input);
      router.push(c.projectHref);
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else setFailure(errorMessage(error));
      setBusy(false);
    }
  };

  return (
    <form className="stack" onSubmit={submit} noValidate>
      {failure && <Alert tone="danger">{failure}</Alert>}
      {existing?.reviewComment && <Alert tone="warning" title={c.reviewerComment}>{existing.reviewComment}</Alert>}

      <Card title={c.projectCard}>
        <Field label={c.theme} hint={c.themeHint} error={errors.theme} required>
          {({ id, invalid }) => (
            <input id={id} className={invalid ? "input input--invalid" : "input"} value={theme} maxLength={THEME_MAX} onChange={(e) => setTheme(e.target.value)} />
          )}
        </Field>
        <Field label={c.summary} hint={`${c.summaryHint} · ${c.count(summary.length, SUMMARY_MAX)}`} error={errors.summary} required>
          {({ id, invalid }) => (
            <textarea id={id} className={invalid ? "input input--area input--invalid" : "input input--area"} value={summary} maxLength={SUMMARY_MAX} onChange={(e) => setSummary(e.target.value)} />
          )}
        </Field>
      </Card>

      <Card title={c.groupCard} info={c.groupInfo}>
        <p className="proposal__hint">{c.groupHint}</p>
        <Table head={c.columns}>
          {memberIds.map((id) => {
            const student = byId.get(id);
            return (
              <tr key={id}>
                <td>{student?.studentNumber}</td>
                <td>
                  {student?.fullName ?? existing?.members.find((m) => m.id === id)?.fullName} {id === authorId && <span className="proposal__you">{c.you}</span>}
                </td>
                <td>
                  {id !== authorId && (
                    <Button variant="ghost" onClick={() => setMemberIds(memberIds.filter((m) => m !== id))}>
                      {c.remove}
                    </Button>
                  )}
                </td>
              </tr>
            );
          })}
        </Table>
        {errors.members && <p className="field__error" role="alert">{errors.members}</p>}
        {selectable.length === 0 ? (
          <p className="proposal__hint">{c.noCandidates}</p>
        ) : (
          <div className="proposal__add">
            <Field label={c.addLabel}>
              {({ id }) => (
                <select id={id} className="input" value={toAdd} onChange={(e) => setToAdd(e.target.value)}>
                  <option value="">{c.addPlaceholder}</option>
                  {selectable.map((s) => (
                    <option key={s.id} value={s.id}>{s.studentNumber} - {s.fullName}</option>
                  ))}
                </select>
              )}
            </Field>
            <Button
              disabled={!toAdd}
              onClick={() => {
                setMemberIds([...memberIds, Number(toAdd)]);
                setToAdd("");
              }}
            >
              {c.addButton}
            </Button>
          </div>
        )}
      </Card>

      <div className="form-actions">
        <Button type="submit" variant="primary" busy={busy}>
          {busy ? c.submitting : editing ? c.submitEdit : c.submitNew}
        </Button>
        <Button href={c.cancelHref}>{c.cancel}</Button>
      </div>
    </form>
  );
}

export function ProposalForm() {
  const actor = useActor();
  const { projects, editions } = useServices();
  const view = useAsync<ProposalFormView>(async () => {
    const [project, edition] = await Promise.all([projects.getMyProject(actor), editions.getActiveEdition()]);
    const editionId = project?.editionId ?? edition.id;
    return { project, editionId, candidates: await projects.listCandidateMembers(actor, editionId) };
  }, [actor.userId]);

  if (view.loading) return <Loading variant="form" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { project, candidates, editionId } = view.data;
  const blocked = project !== null && project.state !== "CHANGES_REQUESTED";
  return (
    <Stagger className="stack">
      <PageHeader title={project ? c.titleEdit : c.titleNew} subtitle={c.subtitle} />
      {blocked ? (
        <EmptyState title={c.blockedTitle} illustration="lock" action={<Button variant="primary" href={c.projectHref}>{c.blockedAction}</Button>}>
          <p>{c.blockedBody}</p>
          <p>{c.blockedWhy}</p>
        </EmptyState>
      ) : (
        <ProposalEditor authorId={actor.userId} editionId={editionId} existing={project} candidates={candidates} />
      )}
    </Stagger>
  );
}
