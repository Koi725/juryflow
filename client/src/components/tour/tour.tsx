"use client";

import { ArrowLeft, ArrowRight, Check } from "lucide-react";
import { motion } from "motion/react";
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { tourContent as c, tourSteps } from "@/data/tour/tour-content";
import type { TourRole, TourStep } from "@/types/tour/tour-types";

const CARD_WIDTH = 360;
const PAD = 8;
const MARGIN = 16;

type Box = { top: number; left: number; width: number; height: number };
type Layout = { spot: Box; centered: boolean; card: { top: number; left: number } };

export function tourRoleFor(user: { role: "STUDENT" | "PROFESSOR"; admin: boolean }): TourRole {
  if (user.role === "STUDENT") return "student";
  return user.admin ? "admin" : "professor";
}

export function tourDisabled(): boolean {
  try {
    return window.localStorage.getItem(c.disableKey) === "1";
  } catch {
    return false;
  }
}

export function hasSeenTour(userId: number): boolean {
  try {
    return window.localStorage.getItem(`${c.storagePrefix}${userId}`) === "done";
  } catch {
    return true; // storage blocked: do not nag on every visit
  }
}

export function markTourSeen(userId: number): void {
  try {
    window.localStorage.setItem(`${c.storagePrefix}${userId}`, "done");
  } catch {
    // Nothing to remember it with; the tour only starts again from the Help menu.
  }
}

function measure(step: TourStep, cardHeight: number): Layout {
  const width = window.innerWidth;
  const height = window.innerHeight;
  const element = step.target ? document.querySelector<HTMLElement>(`[data-tour="${step.target}"]`) : null;
  if (!element) {
    // No element to point at: the screen is dimmed behind a card in the middle (an empty spotlight keeps the dimming).
    return {
      spot: { top: height / 2, left: width / 2, width: 0, height: 0 },
      centered: true,
      card: { top: Math.max(MARGIN, (height - cardHeight) / 2), left: Math.max(MARGIN, (width - CARD_WIDTH) / 2) },
    };
  }
  element.scrollIntoView?.({ block: "nearest" });
  const r = element.getBoundingClientRect();
  const spot = { top: r.top - PAD, left: r.left - PAD, width: r.width + PAD * 2, height: r.height + PAD * 2 };
  const fitsRight = spot.left + spot.width + MARGIN + CARD_WIDTH <= width - MARGIN;
  const left = fitsRight ? spot.left + spot.width + MARGIN : Math.min(Math.max(MARGIN, spot.left), width - CARD_WIDTH - MARGIN);
  const top = fitsRight ? spot.top : spot.top + spot.height + MARGIN;
  return { spot, centered: false, card: { top: Math.min(Math.max(MARGIN, top), Math.max(MARGIN, height - cardHeight - MARGIN)), left } };
}

/**
 * A first-run walk through the screen: spotlights one element at a time with a short explanation.
 * It can be skipped (Esc or the Skip button) and the caller remembers the outcome.
 */
export function Tour({ role, onClose }: { role: TourRole; onClose: (outcome: "finished" | "skipped") => void }) {
  const steps = tourSteps[role];
  const [index, setIndex] = useState(0);
  const [layout, setLayout] = useState<Layout | null>(null);
  const card = useRef<HTMLDivElement>(null);
  const primary = useRef<HTMLButtonElement>(null);
  const step = steps[index];
  const last = index === steps.length - 1;

  const place = useCallback(() => setLayout(measure(step, card.current?.offsetHeight ?? 200)), [step]);

  useLayoutEffect(() => {
    place();
    window.addEventListener("resize", place);
    return () => window.removeEventListener("resize", place);
  }, [place]);

  const ready = layout !== null;
  useEffect(() => {
    if (ready) primary.current?.focus();
  }, [index, ready]);

  const next = useCallback(() => (last ? onClose("finished") : setIndex((value) => value + 1)), [last, onClose]);
  const back = useCallback(() => setIndex((value) => Math.max(0, value - 1)), []);

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.stopPropagation();
        onClose("skipped");
      } else if (event.key === "ArrowRight") next();
      else if (event.key === "ArrowLeft") back();
      else if (event.key === "Tab") {
        const items = Array.from(card.current?.querySelectorAll<HTMLElement>("button") ?? []);
        if (items.length === 0) return;
        const first = items[0];
        const final = items[items.length - 1];
        if (event.shiftKey && document.activeElement === first) {
          event.preventDefault();
          final.focus();
        } else if (!event.shiftKey && document.activeElement === final) {
          event.preventDefault();
          first.focus();
        }
      }
    };
    document.addEventListener("keydown", onKey, true);
    return () => document.removeEventListener("keydown", onKey, true);
  }, [next, back, onClose]);

  if (typeof document === "undefined" || !layout) return null;
  const { spot } = layout;

  return createPortal(
    <div className="tour">
      <div className="tour__blocker" aria-hidden="true" />
      <motion.div
        className={layout.centered ? "tour__spot tour__spot--none" : "tour__spot"}
        aria-hidden="true"
        initial={false}
        animate={{ top: spot.top, left: spot.left, width: spot.width, height: spot.height, opacity: 1 }}
        transition={{ type: "spring", stiffness: 260, damping: 30 }}
      />
      <motion.div
        ref={card}
        className="tour__card"
        role="dialog"
        aria-modal="true"
        aria-label={c.dialog}
        initial={false}
        animate={{ top: layout.card.top, left: layout.card.left, opacity: 1 }}
        transition={{ type: "spring", stiffness: 260, damping: 30 }}
      >
        <p className="tour__progress">{c.progress(index + 1, steps.length)}</p>
        <h2 className="tour__title">{step.title}</h2>
        <p className="tour__body">{step.body}</p>
        <div className="tour__dots" aria-hidden="true">
          {steps.map((_, dot) => (
            <span key={dot} className={dot === index ? "tour__dot tour__dot--active" : "tour__dot"} />
          ))}
        </div>
        <div className="tour__actions">
          <button type="button" className="tour__skip" onClick={() => onClose("skipped")}>
            {c.skip}
          </button>
          <div className="tour__nav">
            {index > 0 && (
              <button type="button" className="btn btn--secondary" onClick={back}>
                <ArrowLeft size={16} aria-hidden="true" />
                {c.back}
              </button>
            )}
            <button ref={primary} type="button" className="btn btn--primary" onClick={next}>
              {last ? c.finish : c.next}
              {last ? <Check size={16} aria-hidden="true" /> : <ArrowRight size={16} aria-hidden="true" />}
            </button>
          </div>
        </div>
      </motion.div>
    </div>,
    document.body,
  );
}
