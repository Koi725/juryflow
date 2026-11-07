"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { useAuth } from "@/components/auth";
import { Alert, Button, Field } from "@/components/ui";
import { demoAccounts } from "@/data/auth/auth-content";
import { homeFor } from "@/data/app-shell/routes";
import { loginContent as c } from "@/data/login/login-content";
import { useServices } from "@/hooks/use-services";
import { validateLogin } from "@/services/auth/auth-validation";
import { TooManyAttemptsError, ValidationError, errorMessage } from "@/services/common/service-errors";
import type { FieldErrors } from "@/types/common/common-types";

export function Login() {
  const router = useRouter();
  const { login } = useAuth();
  const { dataSource } = useServices();
  const [values, setValues] = useState({ username: "", password: "" });
  const [errors, setErrors] = useState<FieldErrors>({});
  const [failure, setFailure] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  /** Seconds left before another attempt is worth trying (from Retry-After after a 429). */
  const [wait, setWait] = useState(0);

  useEffect(() => {
    if (wait <= 0) return;
    const timer = setTimeout(() => setWait((seconds) => seconds - 1), 1000);
    return () => clearTimeout(timer);
  }, [wait]);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setFailure(null);
    const found = validateLogin(values);
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setBusy(true);
    try {
      const user = await login(values.username.trim(), values.password);
      router.replace(homeFor(user.role));
    } catch (error) {
      if (error instanceof ValidationError && Object.keys(error.fieldErrors).length > 0) setErrors(error.fieldErrors);
      else setFailure(errorMessage(error));
      if (error instanceof TooManyAttemptsError && error.retryAfterSeconds) setWait(error.retryAfterSeconds);
      setBusy(false);
    }
  };

  return (
    <div className="login">
      <div className="login__intro">
        <h1 className="login__brand">{c.title}</h1>
        <p className="login__tagline">{c.subtitle}</p>
      </div>

      <div className={dataSource === "mock" ? "login__panel" : "login__panel login__panel--single"}>
        <form className="login__form" onSubmit={submit} noValidate>
          <h2 className="login__form-title">{c.formTitle}</h2>
          {failure && <Alert tone="danger" title={c.failureTitle}>{failure}</Alert>}
          <Field label={c.usernameLabel} error={errors.username}>
            {({ id, invalid }) => (
              <input
                id={id}
                className={invalid ? "input input--invalid" : "input"}
                autoComplete="username"
                value={values.username}
                onChange={(event) => setValues({ ...values, username: event.target.value })}
              />
            )}
          </Field>
          <Field label={c.passwordLabel} error={errors.password}>
            {({ id, invalid }) => (
              <input
                id={id}
                type="password"
                className={invalid ? "input input--invalid" : "input"}
                autoComplete="current-password"
                value={values.password}
                onChange={(event) => setValues({ ...values, password: event.target.value })}
              />
            )}
          </Field>
          <button type="submit" className="btn btn--primary" disabled={busy || wait > 0}>
            {busy ? c.submitting : wait > 0 ? c.waitFor(wait) : c.submit}
          </button>
        </form>

        {dataSource === "mock" && (
        <div className="login__demo">
          <h2 className="login__demo-title">{c.demoTitle}</h2>
          <p className="login__demo-hint">{c.demoHint}</p>
          <ul className="login__accounts">
            {demoAccounts.map((account) => (
              <li key={account.username}>
                <Button variant="secondary" onClick={() => setValues({ username: account.username, password: account.password })}>
                  <span className="login__account">
                    <strong>{account.label}</strong>
                    <span>{account.description}</span>
                  </span>
                </Button>
              </li>
            ))}
          </ul>
        </div>
        )}
      </div>
    </div>
  );
}
