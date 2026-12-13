"use client";

import { useState, type FormEvent } from "react";
import { useActor } from "@/components/auth";
import { Stagger } from "@/components/motion";
import { Alert, Badge, Button, Card, Field, Loading, PageHeader, Table } from "@/components/ui";
import { Notify } from "@/components/toast";
import { professorsAdminContent as c } from "@/data/professors-admin/professors-admin-content";
import { useAsync } from "@/hooks/use-async";
import { useServices } from "@/hooks/use-services";
import { errorMessage, fieldErrorsOf } from "@/services/common/service-errors";
import { validateNewProfessor } from "@/services/user/user-validation";
import type { FieldErrors } from "@/types/common/common-types";
import type { ProfessorForm } from "@/types/professors-admin/professors-admin-types";

const PAGE_SIZE = 20;
const EMPTY: ProfessorForm = { fullName: "", email: "", username: "", password: "", admin: false };

export function ProfessorsAdmin() {
  const actor = useActor();
  const { users } = useServices();
  const [page, setPage] = useState(0);
  const [form, setForm] = useState<ProfessorForm>(EMPTY);
  const [errors, setErrors] = useState<FieldErrors>({});
  const [success, setSuccess] = useState<string | null>(null);
  const [failure, setFailure] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const list = useAsync(() => users.listAllProfessors(page, PAGE_SIZE), [page]);

  if (list.loading && !list.data) return <Loading variant="table" />;
  if (list.error || !list.data) return <Alert tone="danger" title={c.loadError}>{list.error}</Alert>;
  const { items, totalElements, totalPages } = list.data;

  const say = (text: string | null, problem: string | null = null) => {
    setSuccess(text);
    setFailure(problem);
  };

  const create = async (event: FormEvent) => {
    event.preventDefault();
    say(null);
    const found = validateNewProfessor(form, items);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    setBusy(true);
    try {
      const created = await users.createProfessor(actor, form);
      say(c.created(created.fullName));
      setForm(EMPTY);
      list.reload();
    } catch (error) {
      const fields = fieldErrorsOf(error);
      if (fields) setErrors(fields);
      else say(null, errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  const toggleAdmin = async (id: number, name: string, admin: boolean) => {
    say(null);
    try {
      await users.setAdmin(actor, id, admin);
      say(admin ? c.granted(name) : c.revoked(name));
      list.reload();
    } catch (error) {
      say(null, errorMessage(error));
    }
  };

  const field = (name: keyof Omit<ProfessorForm, "admin">, type = "text") => ({ id, invalid }: { id: string; invalid: boolean }) => (
    <input id={id} type={type} autoComplete="off" className={invalid ? "input input--invalid" : "input"} value={form[name]} onChange={(e) => setForm({ ...form, [name]: e.target.value })} />
  );

  return (
    <Stagger className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} />
      <Notify message={success} />
      {failure && <Alert tone="danger">{failure}</Alert>}

      <Card title={c.listCard}>
        <Table head={c.columns}>
          {items.map((user) => (
            <tr key={user.id}>
              <td>{user.fullName}</td>
              <td>{user.username}</td>
              <td>{user.email}</td>
              <td><Badge tone={user.admin ? "accent" : "neutral"}>{user.admin ? c.roles.admin : c.roles.professor}</Badge></td>
              <td><Badge tone={user.active ? "success" : "neutral"}>{user.active ? c.active : c.inactive}</Badge></td>
              <td>
                {user.id === actor.userId ? (
                  <span className="professors__you" title={c.ownRightsHint}>{c.you}</span>
                ) : (
                  <Button variant="ghost" onClick={() => toggleAdmin(user.id, user.fullName, !user.admin)}>{user.admin ? c.revokeAdmin : c.grantAdmin}</Button>
                )}
              </td>
            </tr>
          ))}
        </Table>
        <div className="paging">
          <span>{c.count(totalElements)} - {c.pageOf(page + 1, totalPages)}</span>
          <Button variant="ghost" disabled={page === 0} onClick={() => setPage(page - 1)}>{c.previous}</Button>
          <Button variant="ghost" disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)}>{c.next}</Button>
        </div>
      </Card>

      <form onSubmit={create} noValidate>
        <Card title={c.createCard}>
          <div className="professors__form">
            <Field label={c.fields.fullName} error={errors.fullName} required>{field("fullName")}</Field>
            <Field label={c.fields.email} error={errors.email} required>{field("email")}</Field>
            <Field label={c.fields.username} error={errors.username} required>{field("username")}</Field>
            <Field label={c.fields.password} hint={c.passwordHint} error={errors.password} required>{field("password", "password")}</Field>
            <Field label={c.fields.admin} hint={c.adminHint}>
              {({ id }) => <input id={id} type="checkbox" className="professors__check" checked={form.admin} onChange={(e) => setForm({ ...form, admin: e.target.checked })} />}
            </Field>
          </div>
          <div className="form-actions">
            <Button type="submit" variant="primary" busy={busy}>{busy ? c.creating : c.create}</Button>
          </div>
        </Card>
      </form>
    </Stagger>
  );
}
