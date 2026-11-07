"use client";

import { useState, type FormEvent } from "react";
import { useAuth } from "@/components/auth";
import { Alert, Card, Field, KeyValue, PageHeader } from "@/components/ui";
import { accountContent as c } from "@/data/account/account-content";
import { useServices } from "@/hooks/use-services";
import { validateChangePassword } from "@/services/auth/auth-validation";
import { errorMessage, fieldErrorsOf } from "@/services/common/service-errors";
import type { PasswordForm } from "@/types/account/account-types";
import type { FieldErrors } from "@/types/common/common-types";

const EMPTY: PasswordForm = { currentPassword: "", newPassword: "", confirmation: "" };

export function Account() {
  const { user } = useAuth();
  const { auth } = useServices();
  const [form, setForm] = useState<PasswordForm>(EMPTY);
  const [errors, setErrors] = useState<FieldErrors>({});
  const [failure, setFailure] = useState<string | null>(null);
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setFailure(null);
    setDone(false);
    const found = validateChangePassword(form, form.confirmation);
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      await auth.changePassword({ currentPassword: form.currentPassword, newPassword: form.newPassword });
      setForm(EMPTY);
      setDone(true);
    } catch (error) {
      const fields = fieldErrorsOf(error);
      if (fields) setErrors(fields);
      else setFailure(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  const password = (name: keyof PasswordForm, id: string, invalid: boolean) => (
    <input id={id} type="password" autoComplete="off" className={invalid ? "input input--invalid" : "input"} value={form[name]} onChange={(e) => setForm({ ...form, [name]: e.target.value })} />
  );

  const role = user?.role === "STUDENT" ? c.roles.STUDENT : user?.admin ? c.roles.ADMIN : c.roles.PROFESSOR;
  return (
    <div className="stack">
      <PageHeader title={c.title} subtitle={c.subtitle} />
      {user && (
        <Card title={c.profileCard}>
          <KeyValue pairs={[[c.profile.name, user.fullName], [c.profile.username, user.username], [c.profile.email, user.email], [c.profile.role, role]]} />
        </Card>
      )}
      <form className="stack" onSubmit={submit} noValidate>
        {done && <Alert tone="success">{c.success}</Alert>}
        {failure && <Alert tone="danger">{failure}</Alert>}
        <Card title={c.passwordCard}>
          <div className="account__form">
            <Field label={c.current} error={errors.currentPassword} required>{({ id, invalid }) => password("currentPassword", id, invalid)}</Field>
            <Field label={c.next} hint={c.nextHint} error={errors.newPassword} required>{({ id, invalid }) => password("newPassword", id, invalid)}</Field>
            <Field label={c.confirmation} error={errors.confirmation} required>{({ id, invalid }) => password("confirmation", id, invalid)}</Field>
          </div>
          <div className="form-actions">
            <button type="submit" className="btn btn--primary" disabled={busy}>{busy ? c.submitting : c.submit}</button>
          </div>
        </Card>
      </form>
    </div>
  );
}
