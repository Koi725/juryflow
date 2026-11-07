import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { StatusBadge } from "./status-badge";
import { statusContent } from "@/data/status-badge/status-badge-content";
import { WORKFLOW_STATES } from "@/types/project/project-types";

describe("StatusBadge", () => {
  it("has a label and tone for every workflow state", () => {
    expect(Object.keys(statusContent).sort()).toEqual([...WORKFLOW_STATES].sort());
  });

  it.each(WORKFLOW_STATES)("renders the badge of %s", (state) => {
    render(<StatusBadge state={state} />);

    expect(screen.getByText(statusContent[state].label)).toBeInTheDocument();
  });
});
