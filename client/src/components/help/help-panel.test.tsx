import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { HelpPanel, helpFor } from "./help-panel";
import { adminNav, professorNav, studentNav } from "@/data/app-shell/app-shell-content";
import { routes } from "@/data/app-shell/routes";
import { glossary, helpContent as c, helpScreens } from "@/data/help/help-content";

describe("HelpPanel", () => {
  it("explains the current screen: purpose, who uses it and the steps", async () => {
    render(<HelpPanel open onClose={() => undefined} pathname={routes.gradingSheet} onTour={() => undefined} />);

    const dialog = await screen.findByRole("dialog", { name: c.panel });
    const screenHelp = helpScreens[routes.gradingSheet];
    expect(dialog).toHaveTextContent(screenHelp.title);
    expect(dialog).toHaveTextContent(screenHelp.purpose);
    expect(dialog).toHaveTextContent(screenHelp.who);
    for (const step of screenHelp.steps) expect(dialog).toHaveTextContent(step);
  });

  it("lists the glossary: edition, milestone, deliverable, supervisor, jury, defence, criteria, weights, minutes", async () => {
    render(<HelpPanel open onClose={() => undefined} pathname={routes.studentDashboard} onTour={() => undefined} />);
    await screen.findByRole("dialog");

    const terms = ["Edition", "Milestone", "Deliverable", "Supervisor", "Jury", "Defence", "Criteria", "Weights", "Minutes"];
    for (const term of terms) {
      expect(screen.getByText(term, { selector: "dt" })).toBeInTheDocument();
    }
    expect(glossary.map((entry) => entry.term)).toEqual(terms);
  });

  it("lists the keyboard shortcuts, including the one that opened it", async () => {
    render(<HelpPanel open onClose={() => undefined} pathname="/" onTour={() => undefined} />);

    expect(await screen.findByText("F1")).toBeInTheDocument();
    expect(screen.getByText(/Ctrl\+K or Cmd\+K/)).toBeInTheDocument();
  });

  it("falls back to general help on a page without its own entry, and ignores a trailing slash", () => {
    expect(helpFor("/nowhere")).toBe(c.fallback);
    expect(helpFor("/student")).toBe(helpScreens[routes.studentDashboard]);
  });

  it("restarts the tour from the panel and closes with Escape", async () => {
    const onTour = vi.fn();
    const onClose = vi.fn();
    render(<HelpPanel open onClose={onClose} pathname={routes.account} onTour={onTour} />);

    await userEvent.click(await screen.findByRole("button", { name: c.restartTour }));
    expect(onTour).toHaveBeenCalledOnce();

    await userEvent.keyboard("{Escape}");
    await waitFor(() => expect(onClose).toHaveBeenCalled());
  });

  it("has help for every screen in the menu", () => {
    const hrefs = [...studentNav, ...professorNav, adminNav].flatMap((group) => group.items.map((item) => item.href));
    for (const href of hrefs) expect(helpScreens[href], href).toBeDefined();
    for (const screenHelp of Object.values(helpScreens)) {
      expect(screenHelp.steps.length).toBeGreaterThan(0);
      expect(screenHelp.purpose.length).toBeGreaterThan(20);
    }
  });
});
