"use client";

import { useState } from "react";
import { useActor } from "@/components/auth";
import { Alert, Badge, Button, Card, Field, Loading, PageHeader, Table } from "@/components/ui";
import { studentsAdminContent as c } from "@/data/students-admin/students-admin-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { ValidationError, errorMessage } from "@/services/common/service-errors";
import { validateRegistration } from "@/services/student/student-validation";
import type { FieldErrors } from "@/types/common/common-types";
import type { ImportPreview, RegisterStudentInput } from "@/types/student/student-types";

const EMPTY: RegisterStudentInput = { studentNumber: "", fullName: "", email: "", username: "", password: "" };

export function StudentsAdmin() {
  const actor = useActor();
  const { students } = useServices();
  const [query, setQuery] = useState("");
  const [form, setForm] = useState<RegisterStudentInput>(EMPTY);
  const [errors, setErrors] = useState<FieldErrors>({});
  const [success, setSuccess] = useState<string | null>(null);
  const [failure, setFailure] = useState<string | null>(null);
  const [preview, setPreview] = useState<ImportPreview | null>(null);
  const [reading, setReading] = useState(false);
  const [fileKey, setFileKey] = useState(0);

  const list = useAsync(() => students.listStudents(query), [query]);
  const everyone = useAsync(() => students.listStudents(), []);

  if (list.loading && !list.data) return <Loading />;
  if (list.error || !list.data) return <Alert tone="danger" title={c.loadError}>{list.error}</Alert>;

  const field = (name: keyof RegisterStudentInput) => (event: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [name]: event.target.value });
  const input = (name: keyof RegisterStudentInput, id: string, invalid: boolean, type = "text") => (
    <input id={id} type={type} className={invalid ? "input input--invalid" : "input"} value={form[name]} onChange={field(name)} autoComplete="off" />
  );

  const register = async () => {
    setSuccess(null);
    setFailure(null);
    const found = validateRegistration(form, everyone.data ?? []);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    try {
      const created = await students.register(actor, form);
      setSuccess(c.registered(created.fullName));
      setForm(EMPTY);
      list.reload();
      everyone.reload();
    } catch (error) {
      if (error instanceof ValidationError) setErrors(error.fieldErrors);
      else setFailure(errorMessage(error));
    }
  };

  const chooseFile = async (file: File | undefined) => {
    setSuccess(null);
    setFailure(null);
    setPreview(null);
    if (!file) return;
    setReading(true);
    try {
      setPreview(await students.previewImport(actor, file));
    } catch (error) {
      setFailure(errorMessage(error));
    } finally {
      setReading(false);
    }
  };

  const commit = async () => {
    if (!preview) return;
    try {
      const result = await students.commitImport(actor, preview);
      setSuccess(c.imported(result.imported, result.skipped));
      setPreview(null);
      setFileKey(fileKey + 1);
      list.reload();
      everyone.reload();
    } catch (error) {
      setFailure(errorMessage(error));
    }
  };

  return (
    <div className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} />
      {success && <Alert tone="success">{success}</Alert>}
      {failure && <Alert tone="danger">{failure}</Alert>}

      <Card title={c.searchCard} actions={<span className="students__count">{c.count(list.data.length)}</span>}>
        <Field label={c.search}>
          {({ id }) => <input id={id} className="input input--wide" placeholder={c.searchPlaceholder} value={query} onChange={(e) => setQuery(e.target.value)} />}
        </Field>
        {list.data.length === 0 ? (
          <p>{c.empty}</p>
        ) : (
          <Table head={c.columns}>
            {list.data.map((student) => (
              <tr key={student.id}>
                <td>{student.studentNumber}</td>
                <td>{student.fullName}</td>
                <td>{student.email}</td>
                <td>{student.username}</td>
                <td><Badge tone={student.active ? "success" : "neutral"}>{student.active ? c.active : c.inactive}</Badge></td>
              </tr>
            ))}
          </Table>
        )}
      </Card>

      <Card title={c.registerCard}>
        <div className="students__form">
          <Field label={c.fields.studentNumber} error={errors.studentNumber} required>{({ id, invalid }) => input("studentNumber", id, invalid)}</Field>
          <Field label={c.fields.fullName} error={errors.fullName} required>{({ id, invalid }) => input("fullName", id, invalid)}</Field>
          <Field label={c.fields.email} error={errors.email} required>{({ id, invalid }) => input("email", id, invalid)}</Field>
          <Field label={c.fields.username} error={errors.username} required>{({ id, invalid }) => input("username", id, invalid)}</Field>
          <Field label={c.fields.password} hint={c.passwordHint} error={errors.password} required>{({ id, invalid }) => input("password", id, invalid, "password")}</Field>
        </div>
        <div className="form-actions"><Button variant="primary" onClick={register}>{c.register}</Button></div>
      </Card>

      <Card title={c.importCard}>
        <p className="students__hint">{c.importHint}</p>
        <Field label={c.fileLabel}>
          {({ id }) => (
            <input key={fileKey} id={id} type="file" accept=".xlsx,.csv" className="input" onChange={(e) => void chooseFile(e.target.files?.[0])} />
          )}
        </Field>
        <a className="link" href={c.sampleHref} download>{c.sample}</a>
        {reading && <p className="students__hint">{c.reading}</p>}

        {preview?.fileError && <Alert tone="danger" title={c.fileErrorTitle}>{preview.fileError}</Alert>}
        {preview && !preview.fileError && (
          <div className="stack">
            <h3 className="students__preview-title">{c.previewCard} - {preview.fileName}</h3>
            <Table head={c.previewColumns}>
              {preview.rows.map((row) => (
                <tr key={row.rowNumber} className={row.errors.length > 0 ? "students__row--error" : undefined}>
                  <td>{row.rowNumber}</td>
                  <td>{row.studentNumber}</td>
                  <td>{row.fullName}</td>
                  <td>{row.email}</td>
                  <td>{row.username}</td>
                  <td>
                    {row.errors.length === 0 ? (
                      <Badge tone="success">{c.ok}</Badge>
                    ) : (
                      <ul className="students__errors">
                        {row.errors.map((message) => <li key={message}><Badge tone="danger">{message}</Badge></li>)}
                      </ul>
                    )}
                  </td>
                </tr>
              ))}
            </Table>
            <p className="students__hint">{c.summary(preview.rows.length, preview.validCount, preview.errorCount)}</p>
            <div className="form-actions">
              <Button variant="primary" disabled={preview.validCount === 0} onClick={commit}>{c.importValid}</Button>
              <Button onClick={() => { setPreview(null); setFileKey(fileKey + 1); }}>{c.discard}</Button>
            </div>
          </div>
        )}
      </Card>
    </div>
  );
}
