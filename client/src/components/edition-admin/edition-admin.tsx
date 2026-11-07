"use client";

import { useState } from "react";
import { useActor } from "@/components/auth";
import { Alert, Badge, Button, Card, Field, Loading, PageHeader, Table } from "@/components/ui";
import { editionAdminContent as c } from "@/data/edition-admin/edition-admin-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { formatDateTime, fromInputValue, toInputValue } from "@/lib/format";
import { ValidationError, errorMessage } from "@/services/common/service-errors";
import { validateCriteria, validateMilestone, validateNewEdition, WEIGHT_TOTAL } from "@/services/edition/edition-validation";
import { formatGrade } from "@/services/grading/grade-calculator";
import type { Actor, FieldErrors } from "@/types/common/common-types";
import type { CriterionInput, EditionSettings, Milestone, MilestoneType } from "@/types/edition/edition-types";
import type { EditionAdminView } from "@/types/edition-admin/edition-admin-types";

type Notify = { success: (text: string) => void; failure: (text: string) => void };

function MilestoneEditor({ settings, actor, notify, onSaved }: { settings: EditionSettings; actor: Actor; notify: Notify; onSaved: () => void }) {
  const { editions } = useServices();
  const [editing, setEditing] = useState<Milestone | null>(null);
  const [name, setName] = useState("");
  const [type, setType] = useState<MilestoneType>("INTERMEDIATE");
  const [deadline, setDeadline] = useState("");
  const [errors, setErrors] = useState<FieldErrors>({});

  const reset = () => {
    setEditing(null);
    setName("");
    setType("INTERMEDIATE");
    setDeadline("");
    setErrors({});
  };

  const edit = (milestone: Milestone) => {
    setEditing(milestone);
    setName(milestone.name);
    setType(milestone.type);
    setDeadline(toInputValue(milestone.deadline));
    setErrors({});
  };

  const save = async () => {
    const input = { id: editing?.id, name, type, deadline: fromInputValue(deadline) };
    const found = validateMilestone(input, settings.milestones);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    try {
      await editions.saveMilestone(actor, settings.edition.id, input);
      notify.success(c.milestoneSaved);
      reset();
      onSaved();
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else notify.failure(errorMessage(error));
    }
  };

  const remove = async (milestone: Milestone) => {
    try {
      await editions.deleteMilestone(actor, settings.edition.id, milestone.id);
      onSaved();
    } catch (error) {
      notify.failure(errorMessage(error));
    }
  };

  return (
    <Card title={c.milestonesCard(`${settings.edition.course.name} ${settings.edition.academicYear}`)}>
      {settings.milestones.length === 0 ? (
        <p>{c.noMilestones}</p>
      ) : (
        <Table head={c.milestoneColumns}>
          {settings.milestones.map((milestone) => (
            <tr key={milestone.id}>
              <td>{milestone.name}</td>
              <td>{c.types[milestone.type]}</td>
              <td>{formatDateTime(milestone.deadline)}</td>
              <td className="edition__row-actions">
                <Button variant="ghost" onClick={() => edit(milestone)}>{c.edit}</Button>
                <Button variant="ghost" onClick={() => remove(milestone)}>{c.remove}</Button>
              </td>
            </tr>
          ))}
        </Table>
      )}

      <fieldset className="edition__form">
        <legend className="edition__legend">{editing ? c.formEdit : c.formAdd}</legend>
        <Field label={c.milestoneName} error={errors.name} required>
          {({ id, invalid }) => <input id={id} className={invalid ? "input input--invalid" : "input"} value={name} onChange={(e) => setName(e.target.value)} />}
        </Field>
        <Field label={c.milestoneType} error={errors.type}>
          {({ id }) => (
            <select id={id} className="input" value={type} onChange={(e) => setType(e.target.value as MilestoneType)}>
              <option value="INTERMEDIATE">{c.types.INTERMEDIATE}</option>
              <option value="FINAL">{c.types.FINAL}</option>
            </select>
          )}
        </Field>
        <Field label={c.milestoneDeadline} hint={c.milestoneDeadlineHint} error={errors.deadline} required>
          {({ id, invalid }) => <input id={id} type="datetime-local" className={invalid ? "input input--invalid" : "input"} value={deadline} onChange={(e) => setDeadline(e.target.value)} />}
        </Field>
        <div className="form-actions">
          <Button variant="primary" onClick={save}>{c.saveMilestone}</Button>
          {editing && <Button onClick={reset}>{c.cancelEdit}</Button>}
        </div>
      </fieldset>
    </Card>
  );
}

function CriteriaEditor({ settings, actor, notify, onSaved }: { settings: EditionSettings; actor: Actor; notify: Notify; onSaved: () => void }) {
  const { editions } = useServices();
  const [criteria, setCriteria] = useState<CriterionInput[]>(settings.criteria.map((x) => ({ id: x.id, name: x.name, weight: x.weight })));
  const [scale, setScale] = useState(settings.scale);
  const [errors, setErrors] = useState<FieldErrors>({});

  const total = criteria.reduce((sum, item) => sum + (Number.isFinite(item.weight) ? item.weight : 0), 0);
  const update = (index: number, patch: Partial<CriterionInput>) => setCriteria(criteria.map((item, i) => (i === index ? { ...item, ...patch } : item)));

  const save = async () => {
    const found = validateCriteria(criteria, scale);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    try {
      await editions.saveCriteria(actor, settings.edition.id, criteria, scale);
      notify.success(c.criteriaSaved);
      onSaved();
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else notify.failure(errorMessage(error));
    }
  };

  return (
    <Card title={c.criteriaCard(`${settings.edition.course.name} ${settings.edition.academicYear}`)}>
      <Table head={[c.criterionName, c.criterionWeight, ""]}>
        {criteria.map((item, index) => (
          <tr key={item.id ?? `new-${index}`}>
            <td>
              <input aria-label={`${c.criterionName} ${index + 1}`} className={errors[`name-${index}`] ? "input input--invalid" : "input"} value={item.name} onChange={(e) => update(index, { name: e.target.value })} />
              {errors[`name-${index}`] && <p className="field__error" role="alert">{errors[`name-${index}`]}</p>}
            </td>
            <td>
              <input aria-label={`${c.criterionWeight} ${index + 1}`} type="number" className={errors[`weight-${index}`] ? "input input--small input--invalid" : "input input--small"} value={Number.isFinite(item.weight) ? item.weight : ""} onChange={(e) => update(index, { weight: e.target.value === "" ? Number.NaN : Number(e.target.value) })} />
              {errors[`weight-${index}`] && <p className="field__error" role="alert">{errors[`weight-${index}`]}</p>}
            </td>
            <td><Button variant="ghost" onClick={() => setCriteria(criteria.filter((_, i) => i !== index))}>{c.removeCriterion}</Button></td>
          </tr>
        ))}
        <tr>
          <td><strong>{c.total}</strong></td>
          <td><Badge tone={total === WEIGHT_TOTAL ? "success" : "danger"}>{total}</Badge></td>
          <td />
        </tr>
      </Table>
      {errors.criteria ? <p className="field__error" role="alert">{errors.criteria}</p> : total === WEIGHT_TOTAL && <p className="edition__ok">{c.totalOk}</p>}

      <div className="edition__scale">
        <Field label={c.scaleMin}>
          {({ id }) => <input id={id} type="number" className="input input--small" value={scale.min} onChange={(e) => setScale({ ...scale, min: Number(e.target.value) })} />}
        </Field>
        <Field label={c.scaleMax} error={errors.scale}>
          {({ id }) => <input id={id} type="number" className="input input--small" value={scale.max} onChange={(e) => setScale({ ...scale, max: Number(e.target.value) })} />}
        </Field>
      </div>
      <p className="edition__formula"><strong>{c.formula}.</strong> {c.formulaText}</p>

      <div className="form-actions">
        <Button onClick={() => setCriteria([...criteria, { name: "", weight: 0 }])}>{c.addCriterion}</Button>
        <Button variant="primary" onClick={save}>{c.saveCriteria}</Button>
      </div>
    </Card>
  );
}

export function EditionAdmin() {
  const actor = useActor();
  const { editions } = useServices();
  const [selected, setSelected] = useState<number | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [failure, setFailure] = useState<string | null>(null);
  const [courseId, setCourseId] = useState("");
  const [year, setYear] = useState("");
  const [errors, setErrors] = useState<FieldErrors>({});

  const view = useAsync<EditionAdminView>(async () => {
    const editionId = selected ?? (await editions.getActiveEdition()).id;
    const [courses, comparison, settings] = await Promise.all([editions.listCourses(), editions.compare(), editions.getSettings(editionId)]);
    return { courses, comparison, settings };
  }, [selected]);

  if (view.loading && !view.data) return <Loading />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { courses, comparison, settings } = view.data;
  const notify: Notify = {
    success: (text) => { setFailure(null); setSuccess(text); },
    failure: (text) => { setSuccess(null); setFailure(text); },
  };

  const createEdition = async () => {
    const input = { courseId: Number(courseId), academicYear: year };
    const found = validateNewEdition(input, comparison.map((row) => row.edition));
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    try {
      const created = await editions.createEdition(actor, input);
      notify.success(c.editionCreated);
      setYear("");
      setSelected(created.id);
      view.reload();
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else notify.failure(errorMessage(error));
    }
  };

  return (
    <div className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} />
      {success && <Alert tone="success">{success}</Alert>}
      {failure && <Alert tone="danger">{failure}</Alert>}

      <Card title={c.editionsCard}>
        <Table head={c.editionColumns}>
          {comparison.map((row) => (
            <tr key={row.edition.id}>
              <td>{row.edition.course.name}</td>
              <td>{row.edition.academicYear}</td>
              <td>{row.projects}</td>
              <td>{row.closed}</td>
              <td>{row.averageFinalGrade === null ? c.noGrade : formatGrade(row.averageFinalGrade)}</td>
              <td>
                {row.edition.id === settings.edition.id ? <Badge tone="accent">{c.managing}</Badge> : <Button variant="ghost" onClick={() => setSelected(row.edition.id)}>{c.manage}</Button>}
              </td>
            </tr>
          ))}
        </Table>
      </Card>

      <Card title={c.newEditionCard}>
        <div className="edition__new">
          <Field label={c.course} error={errors.courseId}>
            {({ id, invalid }) => (
              <select id={id} className={invalid ? "input input--invalid" : "input"} value={courseId} onChange={(e) => setCourseId(e.target.value)}>
                <option value="">{c.coursePlaceholder}</option>
                {courses.map((course) => <option key={course.id} value={course.id}>{course.name}</option>)}
              </select>
            )}
          </Field>
          <Field label={c.academicYear} hint={c.academicYearHint} error={errors.academicYear}>
            {({ id, invalid }) => <input id={id} className={invalid ? "input input--invalid" : "input"} value={year} placeholder="2026/2027" onChange={(e) => setYear(e.target.value)} />}
          </Field>
          <Button variant="primary" onClick={createEdition}>{c.createEdition}</Button>
        </div>
      </Card>

      <MilestoneEditor key={`m-${settings.edition.id}`} settings={settings} actor={actor} notify={notify} onSaved={view.reload} />
      <CriteriaEditor key={`c-${settings.edition.id}-${settings.criteria.map((x) => x.id).join("-")}`} settings={settings} actor={actor} notify={notify} onSaved={view.reload} />
    </div>
  );
}
