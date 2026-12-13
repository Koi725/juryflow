import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { StatusBadge } from "@/components/status-badge";
import { statusContent } from "@/data/status-badge/status-badge-content";
import { WORKFLOW_STATES } from "@/types/project/project-types";
import { Card, Field, InfoTip, PageHeader, Tooltip } from "./index";

describe("tooltips", () => {
  it("shows a Tooltip on hover and hides it when the pointer leaves", async () => {
    render(<Tooltip content="What this means"><span>Hover me</span></Tooltip>);
    expect(screen.queryByRole("tooltip")).not.toBeInTheDocument();

    await userEvent.hover(screen.getByText("Hover me"));
    expect(await screen.findByRole("tooltip")).toHaveTextContent("What this means");

    await userEvent.unhover(screen.getByText("Hover me"));
    await waitFor(() => expect(screen.queryByRole("tooltip")).not.toBeInTheDocument());
  });

  it("shows a focusable Tooltip on keyboard focus and closes it with Escape", async () => {
    render(<Tooltip content="Keyboard help" focusable><span>Badge</span></Tooltip>);

    await userEvent.tab();
    const tip = await screen.findByRole("tooltip");
    expect(tip).toHaveTextContent("Keyboard help");
    expect(screen.getByText("Badge").parentElement).toHaveAttribute("aria-describedby", tip.id);

    await userEvent.keyboard("{Escape}");
    await waitFor(() => expect(screen.queryByRole("tooltip")).not.toBeInTheDocument());
  });

  it("opens an InfoTip with a click, keeps it open, and closes it with Escape or a click elsewhere", async () => {
    render(<div><InfoTip topic="Weights">Weights must total 100.</InfoTip><button>elsewhere</button></div>);
    const button = screen.getByRole("button", { name: "More information" });
    expect(button).toHaveAttribute("aria-expanded", "false");

    await userEvent.click(button);
    expect(await screen.findByRole("tooltip")).toHaveTextContent("Weights must total 100.");
    expect(button).toHaveAttribute("aria-expanded", "true");

    await userEvent.keyboard("{Escape}");
    await waitFor(() => expect(screen.queryByRole("tooltip")).not.toBeInTheDocument());

    await userEvent.click(button);
    await screen.findByRole("tooltip");
    await userEvent.click(screen.getByRole("button", { name: "elsewhere" }));
    await waitFor(() => expect(screen.queryByRole("tooltip")).not.toBeInTheDocument());
  });

  it("an InfoTip is reachable by keyboard", async () => {
    render(<InfoTip topic="Rule">Explained.</InfoTip>);

    await userEvent.tab();

    expect(screen.getByRole("button", { name: "More information" })).toHaveFocus();
    expect(await screen.findByRole("tooltip")).toHaveTextContent("Explained.");
  });

  it("puts info on cards, page headers and fields next to their titles, not inside them", async () => {
    render(
      <div>
        <PageHeader title="Page" info="About the page" />
        <Card title="Criteria" info="Weights must total 100">body</Card>
        <Field label="Jury" info="Exactly three professors">{({ id }) => <input id={id} />}</Field>
      </div>,
    );

    expect(screen.getByRole("heading", { level: 1, name: "Page" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { level: 2, name: "Criteria" })).toBeInTheDocument();
    expect(screen.getByLabelText("Jury")).toBeInTheDocument();
    expect(screen.getAllByRole("button", { name: "More information" })).toHaveLength(3);
    await userEvent.click(screen.getAllByRole("button", { name: "More information" })[1]);
    expect(await screen.findByRole("tooltip")).toHaveTextContent("Weights must total 100");
  });
});

describe("status badge tooltips", () => {
  it("every workflow state explains what it means and what comes next", () => {
    for (const state of WORKFLOW_STATES) {
      const { description } = statusContent[state];
      expect(description.length).toBeGreaterThan(30);
      expect(description.split(/[.!?]\s/).length).toBeLessThanOrEqual(3); // one or two sentences
    }
  });

  it.each(WORKFLOW_STATES)("%s shows its explanation on hover", async (state) => {
    render(<StatusBadge state={state} />);

    await userEvent.hover(screen.getByText(statusContent[state].label));

    expect(await screen.findByRole("tooltip")).toHaveTextContent(statusContent[state].description);
  });
});
