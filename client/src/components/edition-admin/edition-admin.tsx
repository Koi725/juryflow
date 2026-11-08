"use client";

import { useState } from "react";
import { useActor } from "@/components/auth";
import { Stagger } from "@/components/motion";
import { Alert, Badge, Button, Card, Field, Loading, PageHeader, Table } from "@/components/ui";
import { Notify } from "@/components/toast";
import { editionAdminContent as c } from "@/data/edition-admin/edition-admin-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { formatDateTime, fromInputValue, toInputValue } from "@/lib/format";
import { errorMessage, fieldErrorsOf } from "@/services/common/service-errors";
import { validateCourse, validateCriteria, validateMilestone, validateNewEdition, WEIGHT_TOTAL } from "@/services/edition/edition-validation";
import type { Actor, FieldErrors } from "@/types/common/common-types";
import type { CriterionInput, EditionSettings, Milestone, MilestoneType } from "@/types/edition/edition-types";
import type { EditionAdminView } from "@/types/edition-admin/edition-admin-types";

type Notify = { success: (text: string) => void; failure: (text: string) => void };

type EditorProps = { settings: EditionSettings; actor: Actor; notify: Notify; onSaved: () => void };

function MilestoneEditor({ settings, actor, notify, onSaved }: EditorProps) {
  const { editions } = useServices();
  const showType = editions.capabilities.milestoneType;
  const [editing, setEditing] = useState<Milestone | null>(null);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [type, setType] = useState<MilestoneType>("INTERMEDIATE");
  const [deadline, setDeadline] = useState("");
  const [errors, setErrors] = useState<FieldErrors>({});

  const reset = () => {
    setEditing(null);
    setName("");
    setDescription("");
    setType("INTERMEDIATE");
    setDeadline("");
    setErrors({});
  };

  const edit = (milestone: Milestone) => {
    setEditing(milestone);
    setName(milestone.name);
    setDescription(milestone.description ?? "");
    setType(milestone.type);
    setDeadline(toInputValue(milestone.deadline));
    setErrors({});
  };

  const save = async () => {
    const input = { id: editing?.id, name, description, type, deadline: fromInputValue(deadline) };
    const found = validateMilestone(input, settings.milestones);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    try {
      await editions.saveMilestone(actor, settings.edition.id, input);
      notify.success(c.milestoneSaved);
      reset();
      onSaved();
    } catch (error) {
      const fields = fieldErrorsOf(error);
      if (fields) setErrors(fields);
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
    <Card title={c.milestonesCard(`${settings.edition.courseName} ${settings.edition.academicYear}`)}>
      {settings.milestones.length === 0 ? (
        <p>{c.noMilestones}</p>
      ) : (
        <Table head={showType ? c.milestoneColumns : c.milestoneColumnsBasic}>
          {settings.milestones.map((milestone) => (
            <tr key={milestone.id}>
              <td>
                {milestone.name}
                {milestone.description && <div className="edition__description">{milestone.description}</div>}
              </td>
              {showType && <td>{c.types[milestone.type]}</td>}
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
        {showType && (
          <Field label={c.milestoneType} error={errors.type} info={c.milestoneTypeInfo}>
            {({ id }) => (
              <select id={id} className="input" value={type} onChange={(e) => setType(e.target.value as MilestoneType)}>
                <option value="INTERMEDIATE">{c.types.INTERMEDIATE}</option>
                <option value="FINAL">{c.types.FINAL}</option>
              </select>
            )}
          </Field>
        )}
        <Field label={c.milestoneDeadline} hint={c.milestoneDeadlineHint} error={errors.deadline} required>
          {({ id, invalid }) => <input id={id} type="datetime-local" className={invalid ? "input input--invalid" : "input"} value={deadline} onChange={(e) => setDeadline(e.target.value)} />}
        </Field>
        <Field label={c.milestoneDescription} error={errors.description}>
          {({ id, invalid }) => <textarea id={id} className={invalid ? "input input--area input--invalid" : "input input--area"} value={description} onChange={(e) => setDescription(e.target.value)} />}
        </Field>
        <div className="form-actions">
          <Button variant="primary" onClick={save}>{c.saveMilestone}</Button>
          {editing && <Button onClick={reset}>{c.cancelEdit}</Button>}
        </div>
      </fieldset>
    </Card>
  );
}

function CriteriaEditor({ settings, actor, notify, onSaved }: EditorProps) {
  const { editions } = useServices();
  const [criteria, setCriteria] = useState<CriterionInput[]>(settings.criteria.map((x) => ({ id: x.id, name: x.name, weight: x.weight })));
  const [scale, setScale] = useState(settings.scale);
  const [errors, setErrors] = useState<FieldErrors>({});

  const total = Math.round(criteria.reduce((sum, item) => sum + (Number.isFinite(item.weight) ? item.weight : 0), 0) * 100) / 100;
  const update = (index: number, patch: Partial<CriterionInput>) => setCriteria(criteria.map((item, i) => (i === index ? { ...item, ...patch } : item)));

  const locked = settings.locked;

  const save = async () => {
    if (locked) return;
    const found = validateCriteria(criteria, scale);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    try {
      await editions.saveCriteria(actor, settings.edition.id, criteria, scale);
      notify.success(c.criteriaSaved);
      onSaved();
    } catch (error) {
      const fields = fieldErrorsOf(error);
      if (fields) setErrors(fields);
      else notify.failure(errorMessage(error));
    }
  };

  return (
    <Card title={c.criteriaCard(`${settings.edition.courseName} ${settings.edition.academicYear}`)} info={c.criteriaInfo}>
      {locked && <Alert tone="warning" title={c.criteriaLockedTitle}>{c.criteriaLocked}</Alert>}
      <Table head={[c.criterionName, c.criterionWeight, ""]}>
        {criteria.map((item, index) => (
          <tr key={item.id ?? `new-${index}`}>
            <td>
              <input aria-label={`${c.criterionName} ${index + 1}`} disabled={locked} className={errors[`name-${index}`] ? "input input--invalid" : "input"} value={item.name} onChange={(e) => update(index, { name: e.target.value })} />
              {errors[`name-${index}`] && <p className="field__error" role="alert">{errors[`name-${index}`]}</p>}
            </td>
            <td>
              <input aria-label={`${c.criterionWeight} ${index + 1}`} disabled={locked} type="number" step="0.01" className={errors[`weight-${index}`] ? "input input--small input--invalid" : "input input--small"} value={Number.isFinite(item.weight) ? item.weight : ""} onChange={(e) => update(index, { weight: e.target.value === "" ? Number.NaN : Number(e.target.value) })} />
              {errors[`weight-${index}`] && <p className="field__error" role="alert">{errors[`weight-${index}`]}</p>}
            </td>
            <td><Button variant="ghost" disabled={locked} onClick={() => setCriteria(criteria.filter((_, i) => i !== index))}>{c.removeCriterion}</Button></td>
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
          {({ id }) => <input id={id} type="number" disabled={locked} className="input input--small" value={scale.min} onChange={(e) => setScale({ ...scale, min: Number(e.target.value) })} />}
        </Field>
        <Field label={c.scaleMax} error={errors.scale}>
          {({ id }) => <input id={id} type="number" disabled={locked} className="input input--small" value={scale.max} onChange={(e) => setScale({ ...scale, max: Number(e.target.value) })} />}
        </Field>
      </div>
      <p className="edition__formula"><strong>{c.formula}.</strong> {c.formulaText}</p>

      <div className="form-actions">
        <Button disabled={locked} onClick={() => setCriteria([...criteria, { name: "", weight: 0 }])}>{c.addCriterion}</Button>
        <Button variant="primary" disabled={locked} onClick={save}>{c.saveCriteria}</Button>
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
  const [courseForm, setCourseForm] = useState({ code: "", name: "" });
  const [courseErrors, setCourseErrors] = useState<FieldErrors>({});
  const [courseId, setCourseId] = useState("");
  const [year, setYear] = useState("");
  const [errors, setErrors] = useState<FieldErrors>({});
  const [editing, setEditing] = useState<{ id: number; year: string; error?: string } | null>(null);
  const [deleting, setDeleting] = useState<number | null>(null);

  const view = useAsync<EditionAdminView>(async () => {
    const all = await editions.listEditions();
    const editionId = selected ?? all[0]?.id ?? null;
    const [courses, settings] = await Promise.all([
      editions.listCourses(),
      editionId === null ? Promise.resolve(null) : editions.getSettings(editionId),
    ]);
    return { courses, editions: all, settings };
  }, [selected]);

  if (view.loading && !view.data) return <Loading variant="table" />;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { courses, editions: rows, settings } = view.data;
  const notify: Notify = {
    success: (text) => { setFailure(null); setSuccess(text); },
    failure: (text) => { setSuccess(null); setFailure(text); },
  };

  const createCourse = async () => {
    const found = validateCourse(courseForm, courses);
    setCourseErrors(found);
    if (Object.keys(found).length > 0) return;
    try {
      await editions.createCourse(actor, courseForm);
      notify.success(c.courseCreated);
      setCourseForm({ code: "", name: "" });
      view.reload();
    } catch (error) {
      const fields = fieldErrorsOf(error);
      if (fields) setCourseErrors(fields);
      else notify.failure(errorMessage(error));
    }
  };

  const saveYear = async () => {
    if (!editing) return;
    const edition = rows.find((row) => row.id === editing.id);
    const found = validateNewEdition({ courseId: edition?.courseId ?? 0, academicYear: editing.year }, rows.filter((row) => row.id !== editing.id));
    if (found.academicYear) {
      setEditing({ ...editing, error: found.academicYear });
      return;
    }
    try {
      await editions.updateEdition(actor, editing.id, editing.year);
      notify.success(c.yearChanged);
      setEditing(null);
      view.reload();
    } catch (error) {
      const fields = fieldErrorsOf(error);
      if (fields?.academicYear) setEditing({ ...editing, error: fields.academicYear });
      else notify.failure(errorMessage(error));
    }
  };

  const confirmDelete = async (id: number) => {
    try {
      await editions.deleteEdition(actor, id);
      notify.success(c.editionDeleted);
      setDeleting(null);
      if (selected === id) setSelected(null);
      view.reload();
    } catch (error) {
      setDeleting(null);
      notify.failure(errorMessage(error));
    }
  };

  const createEdition = async () => {
    const input = { courseId: Number(courseId), academicYear: year };
    const found = validateNewEdition(input, rows);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    try {
      const created = await editions.createEdition(actor, input);
      notify.success(c.editionCreated);
      setYear("");
      setSelected(created.id);
      view.reload();
    } catch (error) {
      const fields = fieldErrorsOf(error);
      if (fields) setErrors(fields);
      else notify.failure(errorMessage(error));
    }
  };

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} />
      <Notify message={success} />
      {failure && <Alert tone="danger">{failure}</Alert>}

      <Card title={c.editionsCard}>
        <Table head={c.editionColumns}>
          {rows.map((edition) => (
            <tr key={edition.id}>
              <td>{edition.courseName}</td>
              <td>
                {editing?.id === edition.id ? (
                  <div>
                    <input aria-label={c.academicYear} className={editing.error ? "input input--small input--invalid" : "input input--small"} value={editing.year} onChange={(e) => setEditing({ ...editing, year: e.target.value, error: undefined })} />
                    {editing.error && <p className="field__error" role="alert">{editing.error}</p>}
                  </div>
                ) : edition.academicYear}
              </td>
              <td>
                {deleting === edition.id ? (
                  <div className="edition__confirm" role="alertdialog" aria-label={c.deleteQuestion(edition.courseName, edition.academicYear)}>
                    <span>{c.deleteQuestion(edition.courseName, edition.academicYear)}</span>
                    <Button variant="danger" onClick={() => confirmDelete(edition.id)}>{c.confirmDelete}</Button>
                    <Button variant="ghost" onClick={() => setDeleting(null)}>{c.cancel}</Button>
                  </div>
                ) : editing?.id === edition.id ? (
                  <div className="edition__row-actions">
                    <Button variant="primary" onClick={saveYear}>{c.saveYear}</Button>
                    <Button variant="ghost" onClick={() => setEditing(null)}>{c.cancel}</Button>
                  </div>
                ) : (
                  <div className="edition__row-actions">
                    {edition.id === settings?.edition.id ? <Badge tone="accent">{c.managing}</Badge> : <Button variant="ghost" onClick={() => setSelected(edition.id)}>{c.manage}</Button>}
                    <Button variant="ghost" onClick={() => setEditing({ id: edition.id, year: edition.academicYear })}>{c.editYear}</Button>
                    <Button variant="ghost" onClick={() => setDeleting(edition.id)}>{c.deleteEdition}</Button>
                  </div>
                )}
              </td>
            </tr>
          ))}
        </Table>
      </Card>

      <Card title={c.coursesCard}>
        {courses.length === 0 ? (
          <p>{c.noCourses}</p>
        ) : (
          <Table head={c.courseColumns}>
            {courses.map((course) => <tr key={course.id}><td>{course.code}</td><td>{course.name}</td></tr>)}
          </Table>
        )}
        <fieldset className="edition__course-form">
          <legend className="edition__legend">{c.newCourse}</legend>
          <Field label={c.courseCode} error={courseErrors.code} required>
            {({ id, invalid }) => <input id={id} className={invalid ? "input input--invalid" : "input"} value={courseForm.code} onChange={(e) => setCourseForm({ ...courseForm, code: e.target.value })} />}
          </Field>
          <Field label={c.courseName} error={courseErrors.name} required>
            {({ id, invalid }) => <input id={id} className={invalid ? "input input--invalid" : "input"} value={courseForm.name} onChange={(e) => setCourseForm({ ...courseForm, name: e.target.value })} />}
          </Field>
          <Button variant="primary" onClick={createCourse}>{c.createCourse}</Button>
        </fieldset>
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
            {({ id, invalid }) => <input id={id} className={invalid ? "input input--invalid" : "input"} value={year} placeholder="2027/2028" onChange={(e) => setYear(e.target.value)} />}
          </Field>
          <Button variant="primary" onClick={createEdition}>{c.createEdition}</Button>
        </div>
      </Card>

      {settings && (
        <>
          <MilestoneEditor key={`m-${settings.edition.id}`} settings={settings} actor={actor} notify={notify} onSaved={view.reload} />
          <CriteriaEditor key={`c-${settings.edition.id}-${settings.criteria.map((x) => x.id).join("-")}`} settings={settings} actor={actor} notify={notify} onSaved={view.reload} />
        </>
      )}
    </Stagger>
  );
}
