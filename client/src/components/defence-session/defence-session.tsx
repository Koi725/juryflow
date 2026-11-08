"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { useActor } from "@/components/auth";
import { StatusBadge } from "@/components/status-badge";
import { Stagger } from "@/components/motion";
import { Alert, Button, Card, EmptyState, Field, Loading, PageHeader, Table } from "@/components/ui";
import { Notify } from "@/components/toast";
import { defenceSessionContent as c } from "@/data/defence-session/defence-session-content";
import { useAsync } from "@/hooks/use-async";
import { useNumberParam } from "@/hooks/use-query-param";
import { useServices } from "@/hooks/use-services";
import { formatDateTime } from "@/lib/format";
import { ValidationError, errorMessage } from "@/services/common/service-errors";
import { validateClosing } from "@/services/defence/defence-validation";
import type { FieldErrors } from "@/types/common/common-types";
import type { SessionRecord } from "@/types/defence/defence-types";
import type { DefenceSessionView } from "@/types/defence-session/defence-session-types";

function SessionEditor({ initial, onChanged }: { initial: SessionRecord; onChanged: (message: string) => void }) {
  const actor = useActor();
  const { defences } = useServices();
  const [record, setRecord] = useState<SessionRecord>(initial);
  const [errors, setErrors] = useState<FieldErrors>({});
  const [failure, setFailure] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const locked = initial.closed;

  const planned = record.times.reduce((sum, t) => sum + t.plannedMin, 0);
  const used = record.times.reduce((sum, t) => sum + (Number.isFinite(t.usedMin) ? t.usedMin : 0), 0);

  const run = async (close: boolean) => {
    setFailure(null);
    if (close) {
      const found = validateClosing(record);
      setErrors(found);
      if (Object.keys(found).length > 0) return;
    }
    setBusy(true);
    try {
      if (close) await defences.closeSession(actor, record);
      else await defences.saveSession(actor, record);
      onChanged(close ? c.closed : c.saved);
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else setFailure(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Stagger className="stack">
      {failure && <Alert tone="danger">{failure}</Alert>}
      {locked && <Alert tone="neutral">{c.closedNote}</Alert>}

      <Card title={c.participantsCard}>
        <Table head={c.participantColumns}>
          {record.attendance.map((entry, index) => (
            <tr key={`${entry.role}-${entry.person.id}`}>
              <td>{entry.person.fullName}</td>
              <td>{c.roles[entry.role]}</td>
              <td>
                <input
                  type="checkbox"
                  aria-label={`${entry.person.fullName} present`}
                  disabled={locked}
                  checked={entry.present}
                  onChange={(e) => setRecord({ ...record, attendance: record.attendance.map((a, i) => (i === index ? { ...a, present: e.target.checked } : a)) })}
                />
              </td>
            </tr>
          ))}
        </Table>
        {errors.attendance && <p className="field__error" role="alert">{errors.attendance}</p>}
      </Card>

      <Card title={c.timesCard}>
        <Table head={c.timeColumns}>
          {record.times.map((time, index) => (
            <tr key={time.party}>
              <td>{time.party}</td>
              <td>{time.plannedMin}</td>
              <td>
                <input
                  type="number"
                  min={0}
                  aria-label={c.usedLabel(time.party)}
                  disabled={locked}
                  className={errors[`time-${index}`] ? "input input--small input--invalid" : "input input--small"}
                  value={Number.isFinite(time.usedMin) ? time.usedMin : ""}
                  onChange={(e) => setRecord({ ...record, times: record.times.map((t, i) => (i === index ? { ...t, usedMin: e.target.value === "" ? Number.NaN : Number(e.target.value) } : t)) })}
                />
                {errors[`time-${index}`] && <p className="field__error" role="alert">{errors[`time-${index}`]}</p>}
              </td>
            </tr>
          ))}
        </Table>
        <p className="session__totals">{c.totals(planned, used)}</p>
      </Card>

      <Card title={c.behaviourCard}>
        {record.behaviour.map((entry, index) => (
          <Field key={entry.student.id} label={c.behaviourLabel(entry.student.fullName)} error={errors[`note-${index}`]}>
            {({ id }) => (
              <textarea
                id={id}
                className="input input--area"
                disabled={locked}
                placeholder={c.behaviourPlaceholder}
                value={entry.note}
                onChange={(e) => setRecord({ ...record, behaviour: record.behaviour.map((b, i) => (i === index ? { ...b, note: e.target.value } : b)) })}
              />
            )}
          </Field>
        ))}
      </Card>

      <div className="form-actions">
        {locked ? (
          <Button variant="primary" href={`${c.gradingHref}?id=${record.projectId}`}>{c.continueToGrading}</Button>
        ) : (
          <>
            <Button variant="primary" busy={busy} onClick={() => run(true)}>{busy ? c.closing : c.close}</Button>
            <Button disabled={busy} onClick={() => run(false)}>{c.save}</Button>
          </>
        )}
        <Button variant="ghost" href={c.dashboardHref}>{c.back}</Button>
      </div>
    </Stagger>
  );
}

export function DefenceSession() {
  const router = useRouter();
  const actor = useActor();
  const idParam = useNumberParam("id");
  const { defences } = useServices();
  const [message, setMessage] = useState<string | null>(null);

  const view = useAsync<DefenceSessionView>(async () => {
    const juries = await defences.listJuriesOf(actor);
    const current = juries.find((j) => j.project.id === idParam) ?? juries.find((j) => j.project.state === "DEFENCE_SCHEDULED") ?? juries[0] ?? null;
    return { juries, current, session: current ? await defences.getSession(actor, current.project.id) : null };
  }, [actor.userId, idParam]);

  if (view.loading && !view.data) return <Loading variant="form" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { juries, current, session } = view.data;
  if (!current || !session) {
    return (
      <Stagger className="stack">
        <PageHeader title={c.title} />
        <EmptyState title={c.emptyTitle} illustration="gavel" action={<Button href={c.dashboardHref}>{c.back}</Button>}>{c.emptyBody}</EmptyState>
      </Stagger>
    );
  }

  return (
    <Stagger className="stack">
      <PageHeader
        title={c.title}
        subtitle={`${current.project.theme} - ${formatDateTime(current.defence.startsAt)} - ${current.defence.room}`}
        actions={<StatusBadge state={current.project.state} />}
      />
      <Notify message={message} />
      {juries.length > 1 && (
        <Field label={c.pickLabel}>
          {({ id }) => (
            <select id={id} className="input input--wide" value={current.project.id} onChange={(e) => { setMessage(null); router.push(`?id=${e.target.value}`); }}>
              {juries.map((j) => <option key={j.project.id} value={j.project.id}>{j.project.theme}</option>)}
            </select>
          )}
        </Field>
      )}
      <SessionEditor
        key={`${current.project.id}-${session.closed}`}
        initial={session}
        onChanged={(text) => {
          setMessage(text);
          view.reload();
        }}
      />
    </Stagger>
  );
}
