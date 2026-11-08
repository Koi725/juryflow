"use client";

import { Check, Flag, X } from "lucide-react";
import { motion, useReducedMotion } from "motion/react";
import { Card } from "@/components/ui";
import { whatNext, workflowContent as c } from "@/data/project-detail/workflow-content";
import { lifecycleProgress, lifecycleStatus } from "@/services/project/project-stepper";
import type { WorkflowState } from "@/types/project/project-types";

/** The whole lifecycle, from the proposal to the closed project: ticks for done steps, a highlight for the current one. */
export function WorkflowStepper({ state }: { state: WorkflowState }) {
  const steps = lifecycleStatus(state);
  const reduced = useReducedMotion();
  return (
    <Card title={c.card} info={c.cardInfo}>
      <div className="stepper">
        <div className="stepper__rail" aria-hidden="true">
          <motion.span className="stepper__fill" initial={reduced ? false : { scaleX: 0 }} animate={{ scaleX: lifecycleProgress(state) }} transition={{ duration: 0.9, ease: [0.22, 1, 0.36, 1] }} />
        </div>
        <ol className="stepper__list" aria-label={c.listLabel}>
          {steps.map(({ step, status }, index) => (
            <motion.li
              key={step}
              className={`stepper__step stepper__step--${status}`}
              aria-current={status === "current" ? "step" : undefined}
              initial={reduced ? false : { opacity: 0, y: 8 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.08 * index, duration: 0.35 }}
            >
              <span className="stepper__dot" aria-hidden="true">
                {status === "done" ? <Check size={14} strokeWidth={3} /> : status === "stopped" ? <X size={14} strokeWidth={3} /> : status === "current" ? <Flag size={12} /> : index + 1}
              </span>
              <span className="stepper__label">{c.steps[step]}</span>
              <span className="sr-only">{c.stepStatus[status]}</span>
            </motion.li>
          ))}
        </ol>
      </div>
    </Card>
  );
}

/** Who acts next and what they need to do, for the project's current state. */
export function WhatHappensNext({ state }: { state: WorkflowState }) {
  const next = whatNext[state];
  return (
    <Card title={c.next.card} info={c.next.cardInfo}>
      <div className="next">
        <p className="next__actor">
          <span>{c.next.actorLabel}</span>
          <strong>{next.actor}</strong>
        </p>
        <h3 className="next__title">{next.title}</h3>
        <p className="next__body">{next.body}</p>
      </div>
    </Card>
  );
}
