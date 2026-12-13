"use client";

import { ShieldAlert } from "lucide-react";
import { motion } from "motion/react";
import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { useAuth } from "@/components/auth";
import { Alert, Button, Field, InfoTip } from "@/components/ui";
import { demoAccounts } from "@/data/auth/auth-content";
import { homeFor } from "@/data/app-shell/routes";
import { loginContent as c } from "@/data/login/login-content";
import { useServices } from "@/hooks/use-services";
import { validateLogin } from "@/services/auth/auth-validation";
import { TooManyAttemptsError, ValidationError, errorMessage } from "@/services/common/service-errors";
import type { FieldErrors } from "@/types/common/common-types";
import { AuthLayout } from "./auth-layout";

const RING = 2 * Math.PI * 18;

/** The countdown after a 429: a ring that empties while the seconds run down. */
function LockoutPanel({ seconds, total }: { seconds: number; total: number }) {
  return (
    <div className="lockout" role="alert">
      <svg className="lockout__ring" viewBox="0 0 44 44" aria-hidden="true">
        <circle className="lockout__track" cx="22" cy="22" r="18" />
        <motion.circle className="lockout__progress" cx="22" cy="22" r="18" strokeDasharray={RING} initial={false} animate={{ strokeDashoffset: RING * (1 - seconds / Math.max(total, 1)) }} transition={{ duration: 1, ease: "linear" }} />
      </svg>
      <div>
        <p className="lockout__title">
          <ShieldAlert size={16} aria-hidden="true" /> {c.lockoutTitle}
        </p>
        <p className="lockout__body">{c.lockoutBody}</p>
        <p className="lockout__timer">{c.lockoutTimer(seconds)}</p>
      </div>
    </div>
  );
}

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
  const [waitTotal, setWaitTotal] = useState(0);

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
      if (error instanceof TooManyAttemptsError && error.retryAfterSeconds) {
        setWait(error.retryAfterSeconds);
        setWaitTotal(error.retryAfterSeconds);
      }
      setBusy(false);
    }
  };

  return (
    <AuthLayout>
      <div className={dataSource === "mock" ? "login__panel" : "login__panel login__panel--single"}>
        <form className="login__form" onSubmit={submit} noValidate>
          <h2 className="login__form-title">{c.formTitle}</h2>
          {failure && <Alert tone="danger" title={c.failureTitle}>{failure}</Alert>}
          {wait > 0 && <LockoutPanel seconds={wait} total={waitTotal} />}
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
          <Button type="submit" variant="primary" busy={busy} disabled={wait > 0}>
            {busy ? c.submitting : wait > 0 ? c.waitFor(wait) : c.submit}
          </Button>
          <p className="login__no-signup">
            {c.noSignUp}
            <InfoTip topic={c.noSignUp}>{c.noSignUpInfo}</InfoTip>
          </p>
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
    </AuthLayout>
  );
}
