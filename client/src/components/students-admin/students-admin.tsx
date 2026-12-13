"use client";

import { useState } from "react";
import { useActor } from "@/components/auth";
import { Stagger } from "@/components/motion";
import { Alert, Badge, Button, Card, Field, Loading, PageHeader, Table } from "@/components/ui";
import { Notify } from "@/components/toast";
import { studentsAdminContent as c } from "@/data/students-admin/students-admin-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { errorMessage, fieldErrorsOf } from "@/services/common/service-errors";
import { passwordsCsv } from "@/services/student/student-import";
import { validateRegistration } from "@/services/student/student-validation";
import type { FieldErrors } from "@/types/common/common-types";
import type { ImportReport, ImportRowStatus, RegisterStudentInput } from "@/types/student/student-types";
import type { ActiveFilter, StudentsAdminView } from "@/types/students-admin/students-admin-types";

const EMPTY: RegisterStudentInput = { studentNumber: "", fullName: "", email: "", username: "", password: "" };
const PAGE_SIZE = 10;
const STATUS_TONE = { CREATED: "success", SKIPPED_EXISTING: "neutral", ERROR: "danger" } as const satisfies Record<ImportRowStatus, string>;

function PasswordsPanel({ report, onHide }: { report: ImportReport; onHide: () => void }) {
  const [note, setNote] = useState<string | null>(null);
  const rows = report.rows.filter((row) => row.initialPassword);

  const copy = async () => {
    const text = rows.map((row) => `${row.studentNumber}\t${row.username}\t${row.initialPassword}`).join("\n");
    try {
      await navigator.clipboard.writeText(text);
      setNote(c.copied);
    } catch {
      setNote(c.copyFailed);
    }
  };

  const download = () => {
    const url = URL.createObjectURL(new Blob([passwordsCsv(report)], { type: "text/csv" }));
    const link = document.createElement("a");
    link.href = url;
    link.download = c.downloadName;
    link.click();
    URL.revokeObjectURL(url);
  };

  return (
    <Stagger className="stack">
      <Alert tone="warning" title={c.passwordsTitle}>{c.passwordsWarning}</Alert>
      <Table head={c.passwordColumns}>
        {rows.map((row) => (
          <tr key={row.rowNumber}>
            <td>{row.studentNumber}</td>
            <td>{row.username}</td>
            <td><code className="students__password">{row.initialPassword}</code></td>
          </tr>
        ))}
      </Table>
      {note && <p className="students__hint" role="status">{note}</p>}
      <div className="form-actions">
        <Button variant="primary" onClick={() => copy()}>{c.copyAll}</Button>
        <Button onClick={download}>{c.download}</Button>
        <Button variant="ghost" onClick={onHide}>{c.hidePasswords}</Button>
      </div>
    </Stagger>
  );
}

export function StudentsAdmin() {
  const actor = useActor();
  const { students, editions } = useServices();
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState<ActiveFilter>("all");
  const [page, setPage] = useState(0);
  const [editionId, setEditionId] = useState<number | null>(null);
  const [form, setForm] = useState<RegisterStudentInput>(EMPTY);
  const [errors, setErrors] = useState<FieldErrors>({});
  const [success, setSuccess] = useState<string | null>(null);
  const [failure, setFailure] = useState<string | null>(null);
  const [toEnrol, setToEnrol] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [report, setReport] = useState<ImportReport | null>(null);
  const [committed, setCommitted] = useState<ImportReport | null>(null);
  const [busy, setBusy] = useState(false);
  const [fileKey, setFileKey] = useState(0);

  const list = useAsync(
    () => students.listStudents({ q: query, active: filter === "all" ? undefined : filter === "active", page, size: PAGE_SIZE }),
    [query, filter, page],
  );
  const view = useAsync<StudentsAdminView>(async () => {
    const all = await editions.listEditions();
    const selected = editionId ?? all[0]?.id ?? null;
    const [enrolled, everyone] = await Promise.all([
      selected === null ? Promise.resolve([]) : students.listEnrolled(actor, selected),
      students.listStudents({ size: 100 }),
    ]);
    const enrolledIds = new Set(enrolled.map((s) => s.id));
    return { editions: all, enrolled, available: everyone.items.filter((s) => !enrolledIds.has(s.id) && s.active) };
  }, [editionId]);

  if ((list.loading && !list.data) || (view.loading && !view.data)) return <Loading variant="table" />;
  if (list.error || !list.data) return <Alert tone="danger" title={c.loadError}>{list.error}</Alert>;
  if (view.error || !view.data) return <Alert tone="danger" title={c.loadError}>{view.error}</Alert>;

  const { editions: editionList, enrolled, available } = view.data;
  const currentEdition = editionList.find((e) => e.id === (editionId ?? editionList[0]?.id)) ?? null;
  const refresh = () => {
    list.reload();
    view.reload();
  };
  const fail = (error: unknown) => {
    setSuccess(null);
    setFailure(errorMessage(error));
  };
  const ok = (text: string) => {
    setFailure(null);
    setSuccess(text);
  };

  const field = (name: keyof RegisterStudentInput) => (event: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [name]: event.target.value });
  const input = (name: keyof RegisterStudentInput, id: string, invalid: boolean, type = "text") => (
    <input id={id} type={type} className={invalid ? "input input--invalid" : "input"} value={form[name]} onChange={field(name)} autoComplete="off" />
  );

  const register = async () => {
    const found = validateRegistration(form, available.concat(enrolled));
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    try {
      const created = await students.register(actor, form);
      ok(c.registered(created.fullName));
      setForm(EMPTY);
      refresh();
    } catch (error) {
      const fields = fieldErrorsOf(error);
      if (fields) setErrors(fields);
      else fail(error);
    }
  };

  const toggleActive = async (id: number, name: string, active: boolean) => {
    try {
      await students.setActive(actor, id, active);
      ok(c.statusChanged(name, active));
      refresh();
    } catch (error) {
      fail(error);
    }
  };

  const enrol = async () => {
    const target = available.find((s) => s.id === Number(toEnrol));
    if (!currentEdition || !target) return;
    try {
      const result = await students.enrol(actor, currentEdition.id, [target.id]);
      ok(result.enrolled.length > 0 ? c.enrolled(target.fullName) : c.alreadyEnrolled(target.fullName));
      setToEnrol("");
      refresh();
    } catch (error) {
      fail(error);
    }
  };

  const unenrol = async (id: number, name: string) => {
    if (!currentEdition) return;
    try {
      await students.unenrol(actor, currentEdition.id, id);
      ok(c.removed(name));
      refresh();
    } catch (error) {
      fail(error);
    }
  };

  const check = async (chosen: File | undefined) => {
    setSuccess(null);
    setFailure(null);
    setReport(null);
    setCommitted(null);
    setFile(chosen ?? null);
    if (!chosen || !currentEdition) return;
    setBusy(true);
    try {
      setReport(await students.previewImport(actor, currentEdition.id, chosen));
    } catch (error) {
      fail(error);
    } finally {
      setBusy(false);
    }
  };

  const commit = async () => {
    if (!file || !currentEdition) return;
    setBusy(true);
    try {
      const result = await students.commitImport(actor, currentEdition.id, file);
      setReport(null);
      setFile(null);
      setFileKey(fileKey + 1);
      if (result.committed) {
        setCommitted(result);
        ok(c.imported(result.created, result.skippedExisting));
        refresh();
      } else {
        setReport(result); // the server found errors after all: nothing was written
      }
    } catch (error) {
      fail(error);
    } finally {
      setBusy(false);
    }
  };

  const discard = () => {
    setReport(null);
    setFile(null);
    setFileKey(fileKey + 1);
  };

  const { items, totalElements, totalPages } = list.data;
  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} info={c.noSignUpInfo} />
      <Notify message={success} />
      {failure && <Alert tone="danger">{failure}</Alert>}

      <Card title={c.editionCard}>
        {editionList.length === 0 ? (
          <p>{c.noEditions}</p>
        ) : (
          <Field label={c.editionLabel}>
            {({ id }) => (
              <select id={id} className="input input--wide" value={currentEdition?.id ?? ""} onChange={(e) => { setEditionId(Number(e.target.value)); discard(); setCommitted(null); }}>
                {editionList.map((e) => <option key={e.id} value={e.id}>{c.editionOption(e.courseName, e.academicYear)}</option>)}
              </select>
            )}
          </Field>
        )}
      </Card>

      <Card title={c.searchCard} actions={<span className="students__count">{c.count(totalElements)}</span>}>
        <div className="students__filters">
          <Field label={c.search}>
            {({ id }) => <input id={id} className="input input--wide" placeholder={c.searchPlaceholder} value={query} onChange={(e) => { setQuery(e.target.value); setPage(0); }} />}
          </Field>
          <Field label={c.statusFilter}>
            {({ id }) => (
              <select id={id} className="input" value={filter} onChange={(e) => { setFilter(e.target.value as ActiveFilter); setPage(0); }}>
                <option value="all">{c.statusOptions.all}</option>
                <option value="active">{c.statusOptions.active}</option>
                <option value="inactive">{c.statusOptions.inactive}</option>
              </select>
            )}
          </Field>
        </div>
        {items.length === 0 ? (
          <p>{c.empty}</p>
        ) : (
          <Table head={c.columns}>
            {items.map((student) => (
              <tr key={student.id}>
                <td>{student.studentNumber}</td>
                <td>{student.fullName}</td>
                <td>{student.email}</td>
                <td>{student.username}</td>
                <td><Badge tone={student.active ? "success" : "neutral"}>{student.active ? c.active : c.inactive}</Badge></td>
                <td>
                  <Button variant="ghost" aria-label={`${student.active ? c.deactivate : c.reactivate} ${student.fullName}`} onClick={() => toggleActive(student.id, student.fullName, !student.active)}>
                    {student.active ? c.deactivate : c.reactivate}
                  </Button>
                </td>
              </tr>
            ))}
          </Table>
        )}
        <div className="students__pager">
          <Button disabled={page === 0} onClick={() => setPage(page - 1)}>{c.previous}</Button>
          <span className="students__count">{c.pageOf(page + 1, totalPages)}</span>
          <Button disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)}>{c.next}</Button>
        </div>
      </Card>

      <Card title={c.registerCard}>
        <div className="students__form">
          <Field label={c.fields.studentNumber} error={errors.studentNumber} required>{({ id, invalid }) => input("studentNumber", id, invalid)}</Field>
          <Field label={c.fields.fullName} error={errors.fullName} required>{({ id, invalid }) => input("fullName", id, invalid)}</Field>
          <Field label={c.fields.email} error={errors.email} required>{({ id, invalid }) => input("email", id, invalid)}</Field>
          <Field label={c.fields.username} error={errors.username} required>{({ id, invalid }) => input("username", id, invalid)}</Field>
          <Field label={c.fields.password} hint={c.passwordHint} info={c.passwordInfo} error={errors.password} required>{({ id, invalid }) => input("password", id, invalid, "password")}</Field>
        </div>
        <div className="form-actions"><Button variant="primary" onClick={register}>{c.register}</Button></div>
      </Card>

      {currentEdition && (
        <Card title={`${c.enrolmentCard} - ${currentEdition.courseName} ${currentEdition.academicYear}`}>
          {enrolled.length === 0 ? (
            <p>{c.enrolmentEmpty}</p>
          ) : (
            <Table head={c.enrolmentColumns}>
              {enrolled.map((student) => (
                <tr key={student.id}>
                  <td>{student.studentNumber}</td>
                  <td>{student.fullName}</td>
                  <td><Button variant="ghost" aria-label={`${c.remove} ${student.fullName}`} onClick={() => unenrol(student.id, student.fullName)}>{c.remove}</Button></td>
                </tr>
              ))}
            </Table>
          )}
          <div className="students__enrol">
            <Field label={c.enrolLabel}>
              {({ id }) => (
                <select id={id} className="input" value={toEnrol} onChange={(e) => setToEnrol(e.target.value)}>
                  <option value="">{c.enrolPlaceholder}</option>
                  {available.map((s) => <option key={s.id} value={s.id}>{s.studentNumber} - {s.fullName}</option>)}
                </select>
              )}
            </Field>
            <Button disabled={!toEnrol} onClick={() => enrol()}>{c.enrolButton}</Button>
          </div>
        </Card>
      )}

      <Card title={c.importCard}>
        <p className="students__hint">{c.importHint}</p>
        <Field label={c.fileLabel}>
          {({ id }) => (
            <input key={fileKey} id={id} type="file" accept={students.capabilities.importAccept} className="input" disabled={!currentEdition} onChange={(e) => void check(e.target.files?.[0])} />
          )}
        </Field>
        <a className="link" href={c.sampleHref} download>{c.sample}</a>
        {busy && !report && <p className="students__hint">{c.checking}</p>}

        {report && (
          <div className="stack">
            <h3 className="students__preview-title">{c.reportTitle(file?.name ?? "")}</h3>
            <Table head={c.reportColumns}>
              {report.rows.map((row) => (
                <tr key={row.rowNumber} className={row.status === "ERROR" ? "students__row--error" : undefined}>
                  <td>{row.rowNumber}</td>
                  <td>{row.studentNumber}</td>
                  <td>{row.username}</td>
                  <td><Badge tone={STATUS_TONE[row.status]}>{c.statusLabels[row.status]}</Badge></td>
                  <td>{row.message}</td>
                </tr>
              ))}
            </Table>
            <p className="students__hint">{c.summary(report.totalRows, report.created, report.skippedExisting, report.errors)}</p>
            {report.errors > 0 && <Alert tone="danger">{c.blocked}</Alert>}
            <div className="form-actions">
              <Button variant="primary" busy={busy} disabled={report.errors > 0} onClick={() => commit()}>{busy ? c.committing : c.commit}</Button>
              <Button onClick={discard}>{c.discard}</Button>
            </div>
          </div>
        )}

        {committed && committed.created > 0 && <PasswordsPanel report={committed} onHide={() => setCommitted(null)} />}
      </Card>
    </Stagger>
  );
}
