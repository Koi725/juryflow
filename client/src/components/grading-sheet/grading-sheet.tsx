"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { useActor } from "@/components/auth";
import { StatusBadge } from "@/components/status-badge";
import { Stagger } from "@/components/motion";
import { Alert, Button, Card, EmptyState, Field, KeyValue, Loading, PageHeader, Table } from "@/components/ui";
import { Notify } from "@/components/toast";
import { gradingSheetContent as c } from "@/data/grading-sheet/grading-sheet-content";
import { useAsync } from "@/hooks/use-async";
import { useNumberParam } from "@/hooks/use-query-param";
import { useServices } from "@/hooks/use-services";
import { ValidationError, errorMessage } from "@/services/common/service-errors";
import { finalGrades, formatGrade, weightedAverage } from "@/services/grading/grade-calculator";
import { cellKey, validateScores } from "@/services/grading/grading-validation";
import type { FieldErrors } from "@/types/common/common-types";
import type { GradingSheet, ScoreMatrix } from "@/types/grading/grading-types";
import type { GradingSheetView } from "@/types/grading-sheet/grading-sheet-types";

function SheetEditor({ sheet, onChanged }: { sheet: GradingSheet; onChanged: (message: string) => void }) {
  const actor = useActor();
  const { grading } = useServices();
  const mine = sheet.members.find((m) => m.member.id === sheet.callerId);
  const [scores, setScores] = useState<ScoreMatrix>(() =>
    Object.fromEntries(sheet.students.map((s) => [s.id, Object.fromEntries(sheet.criteria.map((k) => [k.id, mine?.scores?.[s.id]?.[k.id] ?? null]))])),
  );
  const [errors, setErrors] = useState<FieldErrors>({});
  const [failure, setFailure] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const editable = sheet.projectState === "DEFENDED" && mine !== undefined && !mine.submitted;
  const liveErrors = validateScores(scores, sheet.students, sheet.criteria, false);

  // Live computation: my draft, plus the scores of members who already submitted.
  const matrices = sheet.members.map((m) => (m.member.id === sheet.callerId ? scores : m.submitted ? m.scores : null));
  const finals = finalGrades(sheet.criteria, sheet.students, matrices);
  const allSubmitted = sheet.members.every((m) => m.submitted || m.member.id === sheet.callerId);

  const setScore = (studentId: number, criterionId: number, raw: string) =>
    setScores({ ...scores, [studentId]: { ...scores[studentId], [criterionId]: raw === "" ? null : Number(raw) } });

  const run = async (submit: boolean) => {
    setFailure(null);
    const found = validateScores(scores, sheet.students, sheet.criteria, submit);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    setBusy(true);
    try {
      const updated = submit ? await grading.submitScores(actor, sheet.projectId, scores) : await grading.saveScores(actor, sheet.projectId, scores);
      onChanged(submit ? (updated.complete ? c.gradedMessage : c.submittedMessage) : c.draftSaved);
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else setFailure(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  const shown = { ...liveErrors, ...errors };
  return (
    <Stagger className="stack">
      {failure && <Alert tone="danger">{failure}</Alert>}
      {mine?.submitted && <Alert tone="neutral">{c.lockedNote}</Alert>}
      {!mine && <Alert tone="neutral">{c.readOnlyNote}</Alert>}
      {errors.sheet && <Alert tone="danger">{errors.sheet}</Alert>}

      {mine && (
        <Card title={c.scoresCard} info={c.scoresInfo}>
          <Table head={[c.criterion, c.weight, ...sheet.students.map((s) => s.fullName)]}>
            {sheet.criteria.map((criterion) => (
              <tr key={criterion.id}>
                <td>{criterion.name}</td>
                <td>{criterion.weight}</td>
                {sheet.students.map((student) => {
                  const key = cellKey(student.id, criterion.id);
                  const value = scores[student.id]?.[criterion.id];
                  return (
                    <td key={student.id}>
                      <input
                        type="number"
                        step="0.1"
                        min={sheet.scale.min}
                        max={sheet.scale.max}
                        aria-label={c.scoreLabel(student.fullName, criterion.name)}
                        disabled={!editable}
                        className={shown[key] ? "input input--small input--invalid" : "input input--small"}
                        value={value ?? ""}
                        onChange={(e) => setScore(student.id, criterion.id, e.target.value)}
                      />
                      {shown[key] && <p className="field__error">{shown[key]}</p>}
                    </td>
                  );
                })}
              </tr>
            ))}
            <tr className="grading__average">
              <td><strong>{c.myAverage}</strong></td>
              <td />
              {sheet.students.map((student) => (
                <td key={student.id}><strong>{formatGrade(weightedAverage(sheet.criteria, scores[student.id]))}</strong></td>
              ))}
            </tr>
          </Table>
        </Card>
      )}

      <Card title={c.summaryCard}>
        <Table
          head={[
            c.student,
            ...sheet.members.map((m) => `${m.member.fullName}${m.member.id === sheet.callerId ? ` ${c.you}` : ""} - ${m.submitted ? c.submitted : c.pending}`),
            c.finalGrade,
          ]}
        >
          {finals.map((row) => (
            <tr key={row.student.id}>
              <td>{row.student.fullName}</td>
              {row.memberGrades.map((grade, index) => (
                <td key={sheet.members[index].member.id}>{grade === null ? <span className="grading__pending">{c.waiting}</span> : formatGrade(grade)}</td>
              ))}
              <td>
                <strong>{formatGrade(row.finalGrade)}</strong>
                {!allSubmitted && !sheet.complete && row.finalGrade !== null && <span className="grading__pending"> {c.provisional}</span>}
              </td>
            </tr>
          ))}
        </Table>
        <p className="grading__note">{c.summaryNote}</p>
      </Card>

      <div className="form-actions">
        {editable && (
          <>
            <Button variant="primary" busy={busy} onClick={() => run(true)}>{busy ? c.submitting : c.submit}</Button>
            <Button disabled={busy} onClick={() => run(false)}>{c.saveDraft}</Button>
          </>
        )}
        <Button href={`${c.minutesHref}?id=${sheet.projectId}`}>{c.minutes}</Button>
        <Button variant="ghost" href={c.dashboardHref}>{c.back}</Button>
      </div>
    </Stagger>
  );
}

export function GradingSheetScreen() {
  const router = useRouter();
  const actor = useActor();
  const idParam = useNumberParam("id");
  const { defences, grading } = useServices();
  const [message, setMessage] = useState<string | null>(null);

  const view = useAsync<GradingSheetView>(async () => {
    const juries = await defences.listJuriesOf(actor);
    const eligible = juries.filter((j) => j.project.state === "DEFENDED" || j.project.state === "GRADED" || j.project.state === "CLOSED");
    const id = idParam ?? (eligible.find((j) => j.project.state === "DEFENDED") ?? eligible[0])?.project.id;
    return { juries: eligible, sheet: id ? await grading.getSheet(actor, id) : null };
  }, [actor.userId, idParam]);

  if (view.loading && !view.data) return <Loading variant="form" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { juries, sheet } = view.data;
  if (!sheet) {
    return (
      <Stagger className="stack">
        <PageHeader title={c.title} />
        <EmptyState title={c.emptyTitle} illustration="gavel" action={<Button href={c.dashboardHref}>{c.back}</Button>}>{c.emptyBody}</EmptyState>
      </Stagger>
    );
  }

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={sheet.projectTitle} actions={<StatusBadge state={sheet.projectState} />} />
      <Notify message={message} />
      {juries.length > 1 && (
        <Field label={c.pickLabel}>
          {({ id }) => (
            <select id={id} className="input input--wide" value={sheet.projectId} onChange={(e) => { setMessage(null); router.push(`?id=${e.target.value}`); }}>
              {juries.map((j) => <option key={j.project.id} value={j.project.id}>{j.project.theme}</option>)}
            </select>
          )}
        </Field>
      )}
      <KeyValue
        pairs={[
          [c.context.edition, c.scale(sheet.scale.min, sheet.scale.max)],
          [c.context.formula, c.formulaText],
        ]}
      />
      <SheetEditor
        key={`${sheet.projectId}-${sheet.projectState}-${sheet.members.map((m) => m.submitted).join("")}`}
        sheet={sheet}
        onChanged={(text) => {
          setMessage(text);
          view.reload();
        }}
      />
    </Stagger>
  );
}
