"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { useActor } from "@/components/auth";
import { StatusBadge } from "@/components/status-badge";
import { Stagger } from "@/components/motion";
import { Alert, Button, Card, EmptyState, Field, Loading, PageHeader, Table } from "@/components/ui";
import { Notify } from "@/components/toast";
import { defenceSchedulingContent as c } from "@/data/defence-scheduling/defence-scheduling-content";
import { useAsync } from "@/hooks/use-async";
import { useNumberParam } from "@/hooks/use-query-param";
import { useServices } from "@/hooks/use-services";
import { formatDateTime } from "@/lib/format";
import { ValidationError, errorMessage } from "@/services/common/service-errors";
import { JURY_SIZE, validateSchedule } from "@/services/defence/defence-validation";
import type { FieldErrors } from "@/types/common/common-types";
import type { Defence } from "@/types/defence/defence-types";
import type { DefenceSchedulingView } from "@/types/defence-scheduling/defence-scheduling-types";
import type { ProjectDetail } from "@/types/project/project-types";
import type { UserResponse } from "@/types/user/user-types";

type FormProps = {
  project: ProjectDetail;
  existing: Defence | null;
  professors: UserResponse[];
  canSchedule: boolean;
  onSaved: (rescheduled: boolean) => void;
};

function ScheduleForm({ project, existing, professors, canSchedule, onSaved }: FormProps) {
  const actor = useActor();
  const { defences, clock } = useServices();
  const [date, setDate] = useState(existing?.startsAt.slice(0, 10) ?? "");
  const [time, setTime] = useState(existing?.startsAt.slice(11, 16) ?? "");
  const [room, setRoom] = useState(existing?.room ?? "");
  const [duration, setDuration] = useState(String(existing?.durationMin ?? 45));
  const [jury, setJury] = useState<string[]>(existing ? existing.jury.map((m) => String(m.id)) : Array(JURY_SIZE).fill(""));
  const [errors, setErrors] = useState<FieldErrors>({});
  const [failure, setFailure] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setFailure(null);
    const input = { projectId: project.id, date, time, room, durationMin: Number(duration), juryIds: jury.map(Number) };
    const found = validateSchedule(input, clock.now());
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      await defences.schedule(actor, input);
      onSaved(existing !== null);
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else setFailure(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  const locked = !canSchedule;
  return (
    <form className="stack" onSubmit={submit} noValidate>
      {failure && <Alert tone="danger">{failure}</Alert>}
      {locked && <Alert tone="warning">{c.noRights}</Alert>}
      <div className="row">
        <Card title={c.scheduleCard(project.theme)}>
          <Field label={c.date} error={errors.date} required>
            {({ id, invalid }) => <input id={id} type="date" disabled={locked} className={invalid ? "input input--invalid" : "input"} value={date} onChange={(e) => setDate(e.target.value)} />}
          </Field>
          <Field label={c.time} error={errors.time} required>
            {({ id, invalid }) => <input id={id} type="time" disabled={locked} className={invalid ? "input input--invalid" : "input"} value={time} onChange={(e) => setTime(e.target.value)} />}
          </Field>
          <Field label={c.room} error={errors.room} required>
            {({ id, invalid }) => <input id={id} disabled={locked} placeholder={c.roomPlaceholder} className={invalid ? "input input--invalid" : "input"} value={room} onChange={(e) => setRoom(e.target.value)} />}
          </Field>
          <Field label={c.duration} error={errors.durationMin} required>
            {({ id, invalid }) => <input id={id} type="number" disabled={locked} className={invalid ? "input input--invalid" : "input"} value={duration} onChange={(e) => setDuration(e.target.value)} />}
          </Field>
        </Card>
        <Card title={c.juryCard} info={c.juryInfo}>
          {jury.map((value, index) => (
            <Field key={index} label={c.juryMember(index + 1)} required>
              {({ id, invalid }) => (
                <select id={id} disabled={locked} className={invalid || errors.jury ? "input input--invalid" : "input"} value={value} onChange={(e) => setJury(jury.map((v, i) => (i === index ? e.target.value : v)))}>
                  <option value="">{c.juryPlaceholder}</option>
                  {professors.map((p) => <option key={p.id} value={p.id}>{p.fullName}</option>)}
                </select>
              )}
            </Field>
          ))}
          {errors.jury ? <p className="field__error" role="alert">{errors.jury}</p> : <p className="field__hint">{c.juryHint}</p>}
        </Card>
      </div>
      <div className="form-actions">
        <Button type="submit" variant="primary" busy={busy} disabled={locked}>{busy ? c.saving : c.save}</Button>
        <Button href={c.dashboardHref}>{c.cancel}</Button>
      </div>
    </form>
  );
}

export function DefenceScheduling() {
  const router = useRouter();
  const actor = useActor();
  const idParam = useNumberParam("id");
  const { projects, defences, users } = useServices();
  const [message, setMessage] = useState<string | null>(null);

  const view = useAsync<DefenceSchedulingView>(async () => {
    const [ready, all, professors] = await Promise.all([
      projects.listByStates(actor, ["FINAL_SUBMITTED", "DEFENCE_SCHEDULED"]),
      defences.listDefences(actor),
      users.listProfessors(),
    ]);
    return { ready, defences: all, professors };
  }, [actor.userId]);

  if (view.loading && !view.data) return <Loading variant="form" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { ready, defences: all, professors } = view.data;
  const project = ready.find((p) => p.id === idParam) ?? ready[0];
  const existing = project ? (all.find((d) => d.project.id === project.id)?.defence ?? null) : null;

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} />
      <Notify message={message} />

      {!project ? (
        <EmptyState title={c.emptyTitle} illustration="calendar" action={<Button href={c.dashboardHref}>{c.cancel}</Button>}>{c.emptyBody}</EmptyState>
      ) : (
        <>
          <Card title={c.readyCard}>
            <Table head={c.readyColumns}>
              {ready.map((p) => {
                const defence = all.find((d) => d.project.id === p.id)?.defence;
                return (
                  <tr key={p.id}>
                    <td>{p.theme}</td>
                    <td>{p.supervisor?.fullName}</td>
                    <td><StatusBadge state={p.state} /></td>
                    <td>{defence ? formatDateTime(defence.startsAt) : c.notScheduled}</td>
                  </tr>
                );
              })}
            </Table>
            {ready.length > 1 && (
              <Field label={c.pickLabel}>
                {({ id }) => (
                  <select id={id} className="input input--wide" value={project.id} onChange={(e) => { setMessage(null); router.push(`?id=${e.target.value}`); }}>
                    {ready.map((p) => <option key={p.id} value={p.id}>{p.theme}</option>)}
                  </select>
                )}
              </Field>
            )}
          </Card>
          <ScheduleForm
            key={`${project.id}-${existing?.startsAt ?? "new"}`}
            project={project}
            existing={existing}
            professors={professors}
            canSchedule={actor.admin || project.supervisor?.id === actor.userId}
            onSaved={(rescheduled) => {
              setMessage(rescheduled ? c.rescheduled : c.saved);
              view.reload();
            }}
          />
        </>
      )}

      <Card title={c.overviewCard}>
        {all.length === 0 ? (
          <p>{c.overviewEmpty}</p>
        ) : (
          <Table head={c.overviewColumns}>
            {all.map(({ defence, project: p }) => (
              <tr key={p.id}>
                <td>{formatDateTime(defence.startsAt)}</td>
                <td>{p.theme}</td>
                <td>{defence.room}</td>
                <td>{defence.jury.map((m) => m.fullName).join(", ")}</td>
                <td><StatusBadge state={p.state} /></td>
              </tr>
            ))}
          </Table>
        )}
      </Card>
    </Stagger>
  );
}
