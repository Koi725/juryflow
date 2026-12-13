"use client";

import { TriangleExclamationPoint, CircleCheck, Info, X, CircleX } from "lucide-react";
import { AnimatePresence, motion } from "motion/react";
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { Alert } from "@/components/ui";
import { toastContent as c } from "@/data/toast/toast-content";
import type { ToastItem, ToastTone } from "@/types/toast/toast-types";

type ToastApi = {
  show: (tone: ToastTone, message: string) => void;
  success: (message: string) => void;
  error: (message: string) => void;
  info: (message: string) => void;
  dismiss: (id: number) => void;
};

const ToastContext = createContext<ToastApi | null>(null);

const ICONS = { success: CircleCheck, danger: CircleX, info: Info, warning: TriangleExclamationPoint } as const;

export function ToastProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<ToastItem[]>([]);
  const nextId = useRef(1);
  const timers = useRef(new Map<number, ReturnType<typeof setTimeout>>());

  const dismiss = useCallback((id: number) => {
    const timer = timers.current.get(id);
    if (timer) clearTimeout(timer);
    timers.current.delete(id);
    setItems((current) => current.filter((item) => item.id !== id));
  }, []);

  const show = useCallback(
    (tone: ToastTone, message: string) => {
      const id = nextId.current++;
      setItems((current) => [...current, { id, tone, message }].slice(-c.maxVisible));
      timers.current.set(id, setTimeout(() => dismiss(id), c.duration[tone]));
    },
    [dismiss],
  );

  useEffect(() => {
    const active = timers.current;
    return () => active.forEach((timer) => clearTimeout(timer));
  }, []);

  const api = useMemo<ToastApi>(
    () => ({ show, dismiss, success: (m) => show("success", m), error: (m) => show("danger", m), info: (m) => show("info", m) }),
    [show, dismiss],
  );

  return (
    <ToastContext.Provider value={api}>
      {children}
      <div className="toaster" role="region" aria-label={c.region}>
        <AnimatePresence initial={false}>
          {items.map((item) => {
            const Icon = ICONS[item.tone];
            return (
              <motion.div
                key={item.id}
                className={`toast toast--${item.tone}`}
                role={item.tone === "danger" ? "alert" : "status"}
                initial={{ opacity: 0, x: 48, scale: 0.96 }}
                animate={{ opacity: 1, x: 0, scale: 1 }}
                exit={{ opacity: 0, x: 48, transition: { duration: 0.18 } }}
                transition={{ type: "spring", stiffness: 420, damping: 32 }}
              >
                <Icon size={18} className="toast__icon" aria-hidden="true" />
                <p className="toast__message">{item.message}</p>
                <button type="button" className="toast__close" onClick={() => dismiss(item.id)} aria-label={c.dismiss}>
                  <X size={14} aria-hidden="true" />
                </button>
              </motion.div>
            );
          })}
        </AnimatePresence>
      </div>
    </ToastContext.Provider>
  );
}

/** The toast API, or null outside a ToastProvider (screens then fall back to inline messages). */
export function useOptionalToast(): ToastApi | null {
  return useContext(ToastContext);
}

export function useToast(): ToastApi {
  const value = useContext(ToastContext);
  if (!value) throw new Error("useToast must be used inside ToastProvider");
  return value;
}

/**
 * Shows an outcome message: as a toast when the app has a toast region, as an inline alert otherwise.
 * It announces each new message once; passing null (or the same text again without clearing it) shows nothing new.
 */
export function Notify({ message, tone = "success" }: { message: string | null; tone?: ToastTone }) {
  const toast = useOptionalToast();
  const shown = useRef<string | null>(null);

  useEffect(() => {
    if (!message) {
      shown.current = null;
      return;
    }
    if (toast && shown.current !== message) {
      shown.current = message;
      toast.show(tone, message);
    }
  }, [message, tone, toast]);

  if (toast || !message) return null;
  return <Alert tone={tone === "danger" ? "danger" : tone}>{message}</Alert>;
}
