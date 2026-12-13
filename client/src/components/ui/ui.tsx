"use client";

import { LoaderCircle } from "lucide-react";
import { motion, type HTMLMotionProps } from "motion/react";
import Link from "next/link";
import { useEffect, useId, useRef, useState, type MouseEvent, type ReactNode } from "react";
import { itemVariants } from "@/components/motion";
import { Illustration } from "./illustrations";
import { InfoTip } from "./tooltip";
import { Skeleton } from "./skeleton";
import { uiContent } from "@/data/ui/ui-content";
import type { ButtonVariant, IllustrationName, SkeletonVariant, Tone } from "@/types/ui/ui-types";

export type ButtonProps = {
  variant?: ButtonVariant;
  href?: string;
  /** Shows a spinner and blocks clicks while an action is running. */
  busy?: boolean;
  children: ReactNode;
  /** May return a promise: the button then shows its spinner until the promise settles. */
  onClick?: (event: MouseEvent<HTMLButtonElement>) => unknown;
} & Omit<HTMLMotionProps<"button">, "className" | "children" | "onClick">;

const MotionLink = motion.create(Link);
const PRESS = { scale: 0.97 } as const;
const HOVER = { y: -1 } as const;

export function Button({ variant = "secondary", href, busy = false, children, disabled, onClick, ...rest }: ButtonProps) {
  const className = `btn btn--${variant}`;
  const [pending, setPending] = useState(false);
  const mounted = useRef(true);
  useEffect(() => {
    mounted.current = true;
    return () => {
      mounted.current = false;
    };
  }, []);

  const handleClick = (event: MouseEvent<HTMLButtonElement>) => {
    const result = onClick?.(event);
    if (result && typeof (result as Promise<unknown>).then === "function") {
      setPending(true);
      const done = () => mounted.current && setPending(false);
      (result as Promise<unknown>).then(done, done);
    }
  };
  if (href && !disabled) {
    return (
      <MotionLink href={href} className={className} whileTap={PRESS} whileHover={HOVER}>
        {children}
      </MotionLink>
    );
  }
  const working = busy || pending;
  const blocked = disabled || working;
  return (
    <motion.button
      type="button"
      className={className}
      disabled={blocked}
      aria-busy={working || undefined}
      onClick={onClick ? handleClick : undefined}
      whileTap={blocked ? undefined : PRESS}
      whileHover={blocked ? undefined : HOVER}
      {...rest}
    >
      {working && <LoaderCircle className="spinner" size={16} aria-hidden="true" />}
      {children}
    </motion.button>
  );
}

export function Spinner({ size = 16 }: { size?: number }) {
  return <LoaderCircle className="spinner" size={size} aria-hidden="true" />;
}

export function Badge({ tone = "neutral", children }: { tone?: Tone; children: ReactNode }) {
  return (
    <motion.span className={`badge badge--${tone}`} initial={{ opacity: 0, scale: 0.85 }} animate={{ opacity: 1, scale: 1 }} transition={{ type: "spring", stiffness: 500, damping: 30 }}>
      {children}
    </motion.span>
  );
}

export function Card({ title, info, actions, children }: { title?: string; info?: string; actions?: ReactNode; children: ReactNode }) {
  return (
    <motion.section className="card" variants={itemVariants}>
      {(title || actions) && (
        <header className="card__header">
          {title && (
            <div className="card__title-row">
              <h2 className="card__title">{title}</h2>
              {info && <InfoTip topic={title}>{info}</InfoTip>}
            </div>
          )}
          {actions && <div className="card__actions">{actions}</div>}
        </header>
      )}
      <div className="card__body">{children}</div>
    </motion.section>
  );
}

export function PageHeader({ title, subtitle, info, actions }: { title: string; subtitle?: string; info?: string; actions?: ReactNode }) {
  return (
    <header className="page-header">
      <div>
        <div className="page-header__title-row">
          <h1 className="page-header__title">{title}</h1>
          {info && <InfoTip topic={title}>{info}</InfoTip>}
        </div>
        {subtitle && <p className="page-header__subtitle">{subtitle}</p>}
      </div>
      {actions && <div className="page-header__actions">{actions}</div>}
    </header>
  );
}

export function Field({
  label,
  error,
  hint,
  info,
  required,
  children,
}: {
  label: string;
  error?: string;
  hint?: string;
  /** A rule the person may not expect, explained in a tooltip next to the label. */
  info?: string;
  required?: boolean;
  children: (props: { id: string; invalid: boolean }) => ReactNode;
}) {
  const id = useId();
  return (
    <div className={error ? "field field--invalid" : "field"}>
      <div className="field__label-row">
        <label htmlFor={id} className="field__label">
          {label}
          {required && <span className="field__required" aria-label={uiContent.required}> *</span>}
        </label>
        {info && <InfoTip topic={label}>{info}</InfoTip>}
      </div>
      {children({ id, invalid: Boolean(error) })}
      {hint && !error && <p className="field__hint">{hint}</p>}
      {error && (
        <p className="field__error" role="alert">
          {error}
        </p>
      )}
    </div>
  );
}

export function Alert({ tone = "accent", title, children }: { tone?: Tone; title?: string; children?: ReactNode }) {
  return (
    <motion.div className={`alert alert--${tone}`} role={tone === "danger" ? "alert" : "status"} initial={{ opacity: 0, y: -6 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.25 }}>
      {title && <strong className="alert__title">{title}</strong>}
      {children && <div>{children}</div>}
    </motion.div>
  );
}

/** Says why the screen is empty and what to do next. The action is usually a Button. */
export function EmptyState({
  title,
  illustration = "inbox",
  action,
  children,
}: {
  title: string;
  illustration?: IllustrationName;
  action?: ReactNode;
  children?: ReactNode;
}) {
  return (
    <motion.div className="empty" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.35 }}>
      <Illustration name={illustration} />
      <p className="empty__title">{title}</p>
      {children && <div className="empty__body">{children}</div>}
      {action && <div className="empty__action">{action}</div>}
    </motion.div>
  );
}

/** The placeholder shown while a screen loads: a skeleton in the shape of the screen, announced as busy. */
export function Loading({ variant = "page" }: { variant?: SkeletonVariant }) {
  return (
    <div className="loading" role="status" aria-busy="true" aria-live="polite">
      <span className="sr-only">{uiContent.loading}</span>
      <Skeleton variant={variant} />
    </div>
  );
}

/** A table with a sticky header and hover rows. */
export function Table({ head, children }: { head: string[]; children: ReactNode }) {
  return (
    <div className="table-wrap">
      <table className="table">
        <thead>
          <tr>
            {head.map((column, index) => (
              <th key={`${column}-${index}`}>{column}</th>
            ))}
          </tr>
        </thead>
        <tbody>{children}</tbody>
      </table>
    </div>
  );
}

export function KeyValue({ pairs }: { pairs: [string, ReactNode][] }) {
  return (
    <dl className="kv">
      {pairs.map(([key, value]) => (
        <div key={key} className="kv__row">
          <dt>{key}</dt>
          <dd>{value}</dd>
        </div>
      ))}
    </dl>
  );
}

/** A progress bar. Without a value it is indeterminate. */
export function ProgressBar({ value, label }: { value?: number; label: string }) {
  const known = typeof value === "number";
  return (
    <div className="progress" role="progressbar" aria-label={label} aria-valuemin={0} aria-valuemax={100} aria-valuenow={known ? Math.round(value) : undefined}>
      <motion.div
        className={known ? "progress__bar" : "progress__bar progress__bar--indeterminate"}
        initial={false}
        animate={known ? { width: `${Math.max(0, Math.min(100, value))}%` } : undefined}
        transition={{ type: "spring", stiffness: 140, damping: 24 }}
      />
    </div>
  );
}
