"use client";

import { animate, motion, useReducedMotion, type Variants } from "motion/react";
import { useEffect, useRef, useState, type ElementType, type HTMLAttributes, type ReactNode } from "react";

const EASE = [0.22, 1, 0.36, 1] as const;

const containerVariants: Variants = {
  hidden: {},
  visible: { transition: { staggerChildren: 0.06, delayChildren: 0.04 } },
};

export const itemVariants: Variants = {
  hidden: { opacity: 0, y: 12 },
  visible: { opacity: 1, y: 0, transition: { duration: 0.38, ease: EASE } },
};

/** Fades and lifts a whole screen in when it appears (re-keyed by the route, so every navigation animates). */
export function PageTransition({ routeKey, children }: { routeKey: string; children: ReactNode }) {
  const reduced = useReducedMotion();
  if (reduced) return <div className="page-transition">{children}</div>;
  return (
    <motion.div key={routeKey} className="page-transition" initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.32, ease: EASE }}>
      {children}
    </motion.div>
  );
}

/** A list or grid whose direct StaggerItem children enter one after the other. */
export function Stagger({ as = "div", className, children }: { as?: "div" | "ul" | "ol" | "tbody"; className?: string; children: ReactNode }) {
  const reduced = useReducedMotion();
  const Component = motion[as] as ElementType;
  if (reduced) {
    const Plain = as as ElementType;
    return <Plain className={className}>{children}</Plain>;
  }
  return (
    <Component className={className} variants={containerVariants} initial="hidden" animate="visible">
      {children}
    </Component>
  );
}

export function StaggerItem({
  as = "div",
  className,
  children,
  ...rest
}: { as?: "div" | "li" | "tr"; className?: string; children: ReactNode } & Pick<HTMLAttributes<HTMLElement>, "aria-current">) {
  const reduced = useReducedMotion();
  const Component = motion[as] as ElementType;
  if (reduced) {
    const Plain = as as ElementType;
    return <Plain className={className} {...rest}>{children}</Plain>;
  }
  return (
    <Component className={className} variants={itemVariants} {...rest}>
      {children}
    </Component>
  );
}

/** A number that counts up from zero when it first shows (it just shows the number with reduced motion). */
export function CountUp({ value, duration = 0.9 }: { value: number; duration?: number }) {
  const reduced = useReducedMotion();
  const [shown, setShown] = useState(reduced ? value : 0);
  const previous = useRef(reduced ? value : 0);

  useEffect(() => {
    if (reduced) {
      setShown(value);
      return;
    }
    const controls = animate(previous.current, value, {
      duration,
      ease: EASE,
      onUpdate: (latest) => setShown(Math.round(latest)),
    });
    previous.current = value;
    return () => controls.stop();
  }, [value, duration, reduced]);

  return <span>{shown}</span>;
}
