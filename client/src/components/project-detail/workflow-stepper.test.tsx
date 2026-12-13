import { render, screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { WhatHappensNext, WorkflowStepper } from "./workflow-stepper";
import { whatNext, workflowContent as c } from "@/data/project-detail/workflow-content";
import { WORKFLOW_STATES } from "@/types/project/project-types";

describe("WorkflowStepper", () => {
  it("lists the whole lifecycle with the current step marked and the done steps announced", () => {
    render(<WorkflowStepper state="IN_PROGRESS" />);

    const list = screen.getByRole("list", { name: c.listLabel });
    const items = within(list).getAllByRole("listitem");
    expect(items.map((item) => item.textContent?.replace(/\d|done|current step|to do|stopped here/g, "").trim())).toEqual(Object.values(c.steps));

    const current = within(list).getByRole("listitem", { current: "step" });
    expect(current).toHaveTextContent(c.steps.deliverables);
    expect(current).toHaveTextContent(c.stepStatus.current);
    expect(items[0]).toHaveTextContent(c.stepStatus.done);
    expect(items[7]).toHaveTextContent(c.stepStatus.todo);
  });

  it("shows a rejected project as stopped, with no current step", () => {
    render(<WorkflowStepper state="REJECTED" />);

    expect(screen.queryByRole("listitem", { current: "step" })).not.toBeInTheDocument();
    expect(screen.getByText(c.stepStatus.stopped)).toBeInTheDocument();
  });

  it("has an info tip that explains the ticks", () => {
    render(<WorkflowStepper state="PROPOSED" />);

    expect(screen.getByRole("heading", { level: 2, name: c.card })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "More information" })).toBeInTheDocument();
  });
});

describe("WhatHappensNext", () => {
  it("says who acts next and what they need to do, for every state", () => {
    for (const state of WORKFLOW_STATES) {
      const next = whatNext[state];
      expect(next.actor.length, state).toBeGreaterThan(0);
      expect(next.title.length, state).toBeGreaterThan(0);
      expect(next.body.length, state).toBeGreaterThan(20);
    }
  });

  it("renders the actor, the action and the explanation", () => {
    render(<WhatHappensNext state="FINAL_SUBMITTED" />);

    expect(screen.getByRole("heading", { level: 2, name: c.next.card })).toBeInTheDocument();
    expect(screen.getByText("The supervisor")).toBeInTheDocument();
    expect(screen.getByRole("heading", { level: 3, name: "Schedule the defence" })).toBeInTheDocument();
    expect(screen.getByText(/exactly three different professors/)).toBeInTheDocument();
  });

  it("tells the group what to do after a request for changes", () => {
    render(<WhatHappensNext state="CHANGES_REQUESTED" />);

    expect(screen.getByText("The group")).toBeInTheDocument();
    expect(screen.getByText("Edit and resubmit the proposal")).toBeInTheDocument();
  });
});
