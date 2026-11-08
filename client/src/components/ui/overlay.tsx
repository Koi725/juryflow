"use client";

import { X } from "lucide-react";
import { AnimatePresence, motion } from "motion/react";
import { useEffect, useRef, type ReactNode } from "react";
import { createPortal } from "react-dom";
import { uiContent } from "@/data/ui/ui-content";

const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

export type OverlayVariant = "modal" | "drawer" | "palette";

/**
 * A dialog on top of the page: a modal in the middle, a drawer on the right or a palette near the top.
 * Escape and a click on the backdrop close it, Tab stays inside it, and the focus goes back to where it was.
 */
export function Overlay({
  open,
  onClose,
  label,
  variant = "modal",
  hideClose = false,
  children,
}: {
  open: boolean;
  onClose: () => void;
  label: string;
  variant?: OverlayVariant;
  hideClose?: boolean;
  children: ReactNode;
}) {
  const panel = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const previous = document.activeElement as HTMLElement | null;
    const focusables = () => Array.from(panel.current?.querySelectorAll<HTMLElement>(FOCUSABLE) ?? []);
    const frame = requestAnimationFrame(() => {
      const preferred = panel.current?.querySelector<HTMLElement>("[data-autofocus]");
      (preferred ?? focusables()[0] ?? panel.current)?.focus();
    });
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.stopPropagation();
        onClose();
        return;
      }
      if (event.key !== "Tab") return;
      const items = focusables();
      if (items.length === 0) {
        event.preventDefault();
        return;
      }
      const first = items[0];
      const last = items[items.length - 1];
      const active = document.activeElement;
      if (event.shiftKey && (active === first || !panel.current?.contains(active))) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && (active === last || !panel.current?.contains(active))) {
        event.preventDefault();
        first.focus();
      }
    };
    document.addEventListener("keydown", onKey, true);
    return () => {
      cancelAnimationFrame(frame);
      document.removeEventListener("keydown", onKey, true);
      previous?.focus?.();
    };
  }, [open, onClose]);

  if (typeof document === "undefined") return null;
  const panelMotion =
    variant === "drawer"
      ? { initial: { x: 48, opacity: 0 }, animate: { x: 0, opacity: 1 }, exit: { x: 48, opacity: 0 } }
      : { initial: { y: variant === "palette" ? -12 : 16, opacity: 0, scale: 0.98 }, animate: { y: 0, opacity: 1, scale: 1 }, exit: { y: 8, opacity: 0, scale: 0.98 } };

  return createPortal(
    <AnimatePresence>
      {open && (
        <motion.div className={`overlay overlay--${variant}`} initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={{ duration: 0.18 }}>
          <div className="overlay__backdrop" onClick={onClose} aria-hidden="true" />
          <motion.div ref={panel} className="overlay__panel" role="dialog" aria-modal="true" aria-label={label} tabIndex={-1} {...panelMotion} transition={{ type: "spring", stiffness: 380, damping: 34 }}>
            {!hideClose && (
              <button type="button" className="overlay__close icon-btn" onClick={onClose} aria-label={uiContent.close}>
                <X size={18} aria-hidden="true" />
              </button>
            )}
            {children}
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>,
    document.body,
  );
}
