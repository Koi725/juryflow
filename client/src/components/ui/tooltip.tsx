"use client";

import { Info } from "lucide-react";
import { AnimatePresence, motion } from "motion/react";
import { useCallback, useEffect, useId, useLayoutEffect, useRef, useState, type ReactNode } from "react";
import { createPortal } from "react-dom";
import { uiContent } from "@/data/ui/ui-content";

const GAP = 8;
const MARGIN = 12;

/** Places the floating box above (or, when there is no room, below) the trigger and keeps it inside the window. */
function useFloatingPosition(open: boolean, trigger: React.RefObject<HTMLElement | null>, floating: React.RefObject<HTMLElement | null>) {
  useLayoutEffect(() => {
    const anchor = trigger.current;
    const box = floating.current;
    if (!open || !anchor || !box) return;
    const place = () => {
      const a = anchor.getBoundingClientRect();
      const b = box.getBoundingClientRect();
      const above = a.top - b.height - GAP >= MARGIN;
      const top = above ? a.top - b.height - GAP : a.bottom + GAP;
      const left = Math.min(Math.max(MARGIN, a.left + a.width / 2 - b.width / 2), window.innerWidth - b.width - MARGIN);
      box.style.setProperty("--float-top", `${Math.round(top)}px`);
      box.style.setProperty("--float-left", `${Math.round(left)}px`);
      box.dataset.side = above ? "top" : "bottom";
    };
    place();
    window.addEventListener("scroll", place, true);
    window.addEventListener("resize", place);
    return () => {
      window.removeEventListener("scroll", place, true);
      window.removeEventListener("resize", place);
    };
  }, [open, trigger, floating]);
}

function Floating({ id, open, anchor, children }: { id: string; open: boolean; anchor: React.RefObject<HTMLElement | null>; children: ReactNode }) {
  const box = useRef<HTMLDivElement>(null);
  useFloatingPosition(open, anchor, box);
  if (typeof document === "undefined") return null;
  return createPortal(
    <AnimatePresence>
      {open && (
        <motion.div ref={box} id={id} role="tooltip" className="floating" initial={{ opacity: 0, scale: 0.96 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, transition: { duration: 0.1 } }} transition={{ duration: 0.14 }}>
          {children}
        </motion.div>
      )}
    </AnimatePresence>,
    document.body,
  );
}

/** Shows a short explanation when the wrapped element is hovered or focused. */
export function Tooltip({ content, focusable = false, children }: { content: ReactNode; focusable?: boolean; children: ReactNode }) {
  const id = useId();
  const [open, setOpen] = useState(false);
  const anchor = useRef<HTMLSpanElement>(null);
  return (
    <span
      ref={anchor}
      className="tip-anchor"
      tabIndex={focusable ? 0 : undefined}
      aria-describedby={open ? id : undefined}
      onMouseEnter={() => setOpen(true)}
      onMouseLeave={() => setOpen(false)}
      onFocus={() => setOpen(true)}
      onBlur={() => setOpen(false)}
      onKeyDown={(event) => event.key === "Escape" && setOpen(false)}
    >
      {children}
      <Floating id={id} open={open} anchor={anchor}>
        {content}
      </Floating>
    </span>
  );
}

/** The (i) button next to a heading or a rule: opens a short explanation on hover, focus or click. */
export function InfoTip({ topic, children }: { topic: string; children: ReactNode }) {
  const id = useId();
  const [hover, setHover] = useState(false);
  const [pinned, setPinned] = useState(false);
  const anchor = useRef<HTMLButtonElement>(null);
  const open = hover || pinned;

  const close = useCallback(() => {
    setHover(false);
    setPinned(false);
  }, []);

  useEffect(() => {
    if (!pinned) return;
    const onKey = (event: KeyboardEvent) => event.key === "Escape" && close();
    const onPointer = (event: PointerEvent) => {
      if (!anchor.current?.contains(event.target as Node)) close();
    };
    document.addEventListener("keydown", onKey);
    document.addEventListener("pointerdown", onPointer);
    return () => {
      document.removeEventListener("keydown", onKey);
      document.removeEventListener("pointerdown", onPointer);
    };
  }, [pinned, close]);

  return (
    <span className="info-tip">
      <button
        ref={anchor}
        type="button"
        className="info-tip__button"
        aria-label={uiContent.moreInfo}
        data-topic={topic}
        aria-expanded={open}
        aria-describedby={open ? id : undefined}
        onClick={() => setPinned((value) => !value)}
        onMouseEnter={() => setHover(true)}
        onMouseLeave={() => setHover(false)}
        onFocus={() => setHover(true)}
        onBlur={() => setHover(false)}
      >
        <Info size={15} aria-hidden="true" />
      </button>
      <Floating id={id} open={open} anchor={anchor}>
        {children}
      </Floating>
    </span>
  );
}
