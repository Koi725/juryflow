"use client";

import { useState } from "react";
import { Alert, Card, Field, Button } from "@/components/ui";
import { Notify } from "@/components/toast";
import { projectDetailContent as c } from "@/data/project-detail/project-detail-content";
import { useServices } from "@/hooks/use-services";
import { errorMessage, fieldErrorsOf } from "@/services/common/service-errors";
import { canReassignSupervisor } from "@/services/project/project-workflow";
import type { Actor } from "@/types/common/common-types";
import type { ProjectDetail } from "@/types/project/project-types";
import type { UserResponse } from "@/types/user/user-types";

/** Administrators only: pick another professor as supervisor, until the defence is scheduled. */
export function SupervisorReassignment({ actor, project, professors, onChanged }: { actor: Actor; project: ProjectDetail; professors: UserResponse[]; onChanged: () => void }) {
  const { projects } = useServices();
  const [choice, setChoice] = useState("");
  const [error, setError] = useState<string | undefined>();
  const [failure, setFailure] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const open = canReassignSupervisor(project.state);

  const save = async () => {
    setFailure(null);
    setMessage(null);
    setError(undefined);
    if (!choice) {
      setError(c.supervisor.placeholder);
      return;
    }
    setBusy(true);
    try {
      const updated = await projects.reassignSupervisor(actor, project.id, Number(choice));
      setMessage(c.supervisor.done(updated.supervisor?.fullName ?? ""));
      setChoice("");
      onChanged();
    } catch (e) {
      const fields = fieldErrorsOf(e);
      if (fields) setError(fields.supervisorId);
      else setFailure(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Card title={c.supervisor.card}>
      <p>{c.supervisor.current(project.supervisor?.fullName ?? c.noSupervisor)}</p>
      <Notify message={message} />
      {failure && <Alert tone="danger">{failure}</Alert>}
      {open ? (
        <div className="supervisor__form">
          <Field label={c.supervisor.label} hint={c.supervisor.hint} error={error}>
            {({ id, invalid }) => (
              <select id={id} className={invalid ? "input input--invalid" : "input"} value={choice} onChange={(e) => setChoice(e.target.value)}>
                <option value="">{c.supervisor.placeholder}</option>
                {professors.filter((p) => p.id !== project.supervisor?.id).map((p) => <option key={p.id} value={p.id}>{p.fullName}</option>)}
              </select>
            )}
          </Field>
          <Button variant="primary" busy={busy} onClick={save}>{busy ? c.supervisor.submitting : c.supervisor.submit}</Button>
        </div>
      ) : (
        <p className="supervisor__locked">{c.supervisor.locked}</p>
      )}
    </Card>
  );
}
