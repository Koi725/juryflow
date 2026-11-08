"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { useActor } from "@/components/auth";
import { StatusBadge } from "@/components/status-badge";
import { Stagger } from "@/components/motion";
import { Alert, Button, EmptyState, Field, Loading, PageHeader, Table } from "@/components/ui";
import { Notify } from "@/components/toast";
import { minutesPreviewContent as c } from "@/data/minutes-preview/minutes-preview-content";
import { useAsync } from "@/hooks/use-async";
import { useNumberParam } from "@/hooks/use-query-param";
import { useServices } from "@/hooks/use-services";
import { formatDateTime } from "@/lib/format";
import { saveFile } from "@/lib/save-file";
import { errorMessage } from "@/services/common/service-errors";
import { formatGrade } from "@/services/grading/grade-calculator";
import type { MinutesPreviewView } from "@/types/minutes-preview/minutes-preview-types";

export function MinutesPreview() {
  const router = useRouter();
  const actor = useActor();
  const idParam = useNumberParam("id");
  const { defences, minutes: minutesService } = useServices();
  const [message, setMessage] = useState<string | null>(null);
  const [failure, setFailure] = useState<string | null>(null);

  const view = useAsync<MinutesPreviewView>(async () => {
    const juries = (await defences.listJuriesOf(actor)).filter((j) => ["DEFENDED", "GRADED", "CLOSED"].includes(j.project.state));
    const id = idParam ?? (juries.find((j) => j.project.state === "GRADED") ?? juries[0])?.project.id;
    return { juries, minutes: id ? await minutesService.getMinutes(actor, id) : null };
  }, [actor.userId, idParam]);

  if (view.loading && !view.data) return <Loading variant="detail" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { juries, minutes } = view.data;
  if (!minutes) {
    return (
      <Stagger className="stack">
        <PageHeader title={c.title} />
        <EmptyState title={c.emptyTitle} illustration="document" action={<Button href={c.dashboardHref}>{c.back}</Button>}>{c.emptyBody}</EmptyState>
      </Stagger>
    );
  }

  const canClose = minutes.projectState === "GRADED" && (actor.admin || minutes.jury.some((m) => m.id === actor.userId));
  const close = async () => {
    setFailure(null);
    try {
      await minutesService.closeProject(actor, minutes.projectId);
      setMessage(c.closed);
      view.reload();
    } catch (error) {
      setFailure(errorMessage(error));
    }
  };

  const downloadPdf = async () => {
    setFailure(null);
    setMessage(null);
    try {
      const saved = await saveFile(await minutesService.downloadPdf(actor, minutes.projectId));
      if (saved) setMessage(c.pdfSaved);
    } catch (error) {
      setFailure(errorMessage(error));
    }
  };

  return (
    <Stagger className="stack">
      <div className="minutes__toolbar stack">
        <PageHeader title={c.title} subtitle={c.subtitle} info={c.draftInfo} actions={<StatusBadge state={minutes.projectState} focusable />} />
        <Notify message={message} />
        {failure && <Alert tone="danger">{failure}</Alert>}
        {juries.length > 1 && (
          <Field label={c.pickLabel}>
            {({ id }) => (
              <select id={id} className="input input--wide" value={minutes.projectId} onChange={(e) => router.push(`?id=${e.target.value}`)}>
                {juries.map((j) => <option key={j.project.id} value={j.project.id}>{j.project.theme}</option>)}
              </select>
            )}
          </Field>
        )}
        <div className="form-actions">
          <Button variant="primary" onClick={() => window.print()}>{c.print}</Button>
          <Button onClick={downloadPdf}>{c.downloadPdf}</Button>
          {canClose && <Button onClick={close}>{c.closeProject}</Button>}
          <Button variant="ghost" href={c.dashboardHref}>{c.back}</Button>
        </div>
      </div>

      <article className="minutes__paper" aria-label={c.heading}>
        {!minutes.official && <p className="minutes__draft">{c.draft}</p>}
        <p className="minutes__institution">{c.institution}</p>
        <h2 className="minutes__heading">{c.heading}</h2>

        <dl className="minutes__meta">
          {([
            [c.meta.course, minutes.course],
            [c.meta.edition, minutes.academicYear],
            [c.meta.project, minutes.projectTitle],
            [c.meta.when, `${formatDateTime(minutes.startsAt)} - ${minutes.room}`],
            [c.meta.supervisor, minutes.supervisor?.fullName ?? c.noSupervisor],
          ] as const).map(([key, value]) => (
            <div key={key} className="minutes__meta-row"><dt>{key}</dt><dd>{value}</dd></div>
          ))}
        </dl>

        <section className="minutes__section">
          <h3 className="minutes__section-title">{c.juryHeading}</h3>
          <Table head={c.juryColumns}>
            {minutes.jury.map((member) => <tr key={member.id}><td>{member.fullName}</td><td>{c.juryRole}</td></tr>)}
          </Table>
        </section>

        <section className="minutes__section">
          <h3 className="minutes__section-title">{c.attendanceHeading}</h3>
          <Table head={c.attendanceColumns}>
            {minutes.attendance.map((entry) => (
              <tr key={`${entry.role}-${entry.person.id}`}><td>{entry.person.fullName}</td><td>{c.roles[entry.role]}</td><td>{entry.present ? c.yes : c.no}</td></tr>
            ))}
          </Table>
        </section>

        <section className="minutes__section">
          <h3 className="minutes__section-title">{c.timesHeading}</h3>
          <Table head={c.timeColumns}>
            {minutes.times.map((time) => <tr key={time.party}><td>{time.party}</td><td>{time.plannedMin}</td><td>{time.usedMin}</td></tr>)}
          </Table>
        </section>

        <section className="minutes__section">
          <h3 className="minutes__section-title">{c.behaviourHeading}</h3>
          {minutes.behaviour.map((entry) => (
            <p key={entry.student.id} className="minutes__note"><strong>{entry.student.fullName}.</strong> {entry.note || c.noNote}</p>
          ))}
        </section>

        <section className="minutes__section">
          <h3 className="minutes__section-title">{c.gradesHeading}</h3>
          <Table head={c.gradeColumns(minutes.scaleMax)}>
            {minutes.finals.map((grade) => (
              <tr key={grade.student.id}>
                <td>{grade.student.fullName}</td>
                <td>
                  <strong>{formatGrade(grade.finalGrade)}</strong>
                  {!minutes.official && grade.finalGrade !== null && <span className="minutes__provisional"> ({c.provisional})</span>}
                </td>
              </tr>
            ))}
          </Table>
        </section>

        <section className="minutes__section">
          <h3 className="minutes__section-title">{c.signatureHeading}</h3>
          <div className="minutes__signatures">
            {minutes.jury.map((member) => (
              <div key={member.id} className="minutes__signature">
                <div className="minutes__line" />
                <span>{member.fullName}</span>
                <span className="minutes__role">{c.juryRole}</span>
              </div>
            ))}
          </div>
        </section>

        <p className="minutes__footer">{c.footer}</p>
      </article>
    </Stagger>
  );
}
