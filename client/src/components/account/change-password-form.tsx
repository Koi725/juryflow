"use client";

import { useState, type FormEvent } from "react";
import { useAuth } from "@/components/auth";
import { Button, Alert, Card, Field } from "@/components/ui";
import { Notify } from "@/components/toast";
import { accountContent as c } from "@/data/account/account-content";
import { useServices } from "@/hooks/use-services";
import { validateChangePassword } from "@/services/auth/auth-validation";
import { errorMessage, fieldErrorsOf } from "@/services/common/service-errors";
import type { PasswordForm } from "@/types/account/account-types";
import type { FieldErrors } from "@/types/common/common-types";

const EMPTY: PasswordForm = { currentPassword: "", newPassword: "", confirmation: "" };

/** The change-password form, used on the account page and on the screen shown when a change is forced. */
export function ChangePasswordForm({ title = c.passwordCard, onChanged }: { title?: string; onChanged?: () => void }) {
  const { refresh } = useAuth();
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
      await refresh();
      onChanged?.();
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

  return (
    <form className="stack" onSubmit={submit} noValidate>
      <Notify message={done ? c.success : null} />
      {failure && <Alert tone="danger">{failure}</Alert>}
      <Card title={title}>
        <div className="account__form">
          <Field label={c.current} error={errors.currentPassword} required>{({ id, invalid }) => password("currentPassword", id, invalid)}</Field>
          <Field label={c.next} hint={c.nextHint} error={errors.newPassword} required>{({ id, invalid }) => password("newPassword", id, invalid)}</Field>
          <Field label={c.confirmation} error={errors.confirmation} required>{({ id, invalid }) => password("confirmation", id, invalid)}</Field>
        </div>
        <div className="form-actions">
          <Button type="submit" variant="primary" busy={busy}>{busy ? c.submitting : c.submit}</Button>
        </div>
      </Card>
    </form>
  );
}
