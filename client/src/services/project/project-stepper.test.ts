import { describe, expect, it } from "vitest";
import { LIFECYCLE_STEPS, lifecycleProgress, lifecycleStatus } from "./project-stepper";
import { WORKFLOW_STATES, type WorkflowState } from "@/types/project/project-types";

const statuses = (state: WorkflowState) => lifecycleStatus(state).map((entry) => entry.status);

describe("lifecycle stepper", () => {
  it("has the eight steps of the lifecycle, in order", () => {
    expect(LIFECYCLE_STEPS).toEqual(["proposal", "evaluation", "supervisor", "deliverables", "finalSubmission", "defence", "grading", "closed"]);
  });

  it("ticks the done steps, highlights the current one and leaves the rest to do", () => {
    expect(statuses("IN_PROGRESS")).toEqual(["done", "done", "done", "current", "todo", "todo", "todo", "todo"]);
    expect(statuses("UNDER_EVALUATION")).toEqual(["done", "current", "todo", "todo", "todo", "todo", "todo", "todo"]);
    expect(statuses("DEFENDED")).toEqual(["done", "done", "done", "done", "done", "done", "current", "todo"]);
  });

  it("a project that needs changes is back at the proposal", () => {
    expect(statuses("CHANGES_REQUESTED")).toEqual(["current", "todo", "todo", "todo", "todo", "todo", "todo", "todo"]);
  });

  it("a rejected project stops at the evaluation", () => {
    expect(statuses("REJECTED")).toEqual(["done", "stopped", "todo", "todo", "todo", "todo", "todo", "todo"]);
  });

  it("a closed project has every step done", () => {
    expect(statuses("CLOSED").every((status) => status === "done")).toBe(true);
  });

  it("has exactly one current or stopped step before the end, for every state", () => {
    for (const state of WORKFLOW_STATES) {
      const active = statuses(state).filter((status) => status === "current" || status === "stopped");
      expect(active.length, state).toBe(state === "CLOSED" ? 0 : 1);
    }
  });

  it("moves forward with the workflow", () => {
    const order: WorkflowState[] = ["PROPOSED", "UNDER_EVALUATION", "APPROVED", "SUPERVISOR_ASSIGNED", "IN_PROGRESS", "FINAL_SUBMITTED", "DEFENCE_SCHEDULED", "DEFENDED", "GRADED", "CLOSED"];
    const progress = order.map(lifecycleProgress);
    expect([...progress].sort((a, b) => a - b)).toEqual(progress);
    expect(progress.at(-1)).toBe(1);
  });
});
