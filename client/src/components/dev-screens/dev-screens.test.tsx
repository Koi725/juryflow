import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { DevScreens } from "./dev-screens";
import { devScreensContent as c } from "@/data/dev-screens/dev-screens-content";
import { statusContent } from "@/data/status-badge/status-badge-content";
import { WORKFLOW_STATES } from "@/types/project/project-types";

describe("DevScreens", () => {
  it("links every screen with its demo user", () => {
    render(<DevScreens />);

    expect(screen.getByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(screen.getAllByRole("link", { name: (name) => name !== c.backLabel })).toHaveLength(c.screens.length);
    expect(screen.getByRole("link", { name: "Jury grading sheet" }).getAttribute("href")).toMatch(/\?id=7&demo=carlos$/);
    expect(screen.getByRole("link", { name: "Student dashboard" }).getAttribute("href")).toMatch(/\?demo=ana$/);
    expect(screen.getByRole("link", { name: "Login" }).getAttribute("href")).not.toMatch(/demo=/);
  });

  it("shows a badge for every workflow state", () => {
    render(<DevScreens />);

    for (const state of WORKFLOW_STATES) {
      expect(screen.getByText(statusContent[state].label)).toBeInTheDocument();
    }
  });

  it("covers the 14 screens of the low-fidelity prototype and the screens added since", () => {
    expect(c.screens.map((s) => s.number)).toEqual(Array.from({ length: 17 }, (_, i) => i + 1));
  });
});
