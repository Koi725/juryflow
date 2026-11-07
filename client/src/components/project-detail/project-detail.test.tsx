import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { ProjectDetailScreen } from "./project-detail";
import { projectDetailContent as c } from "@/data/project-detail/project-detail-content";
import { renderAs } from "@/test-utils/render";

describe("ProjectDetail", () => {
  it("shows the timeline, the deliverables and the audit history of the student's project", async () => {
    renderAs("ana", <ProjectDetailScreen />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByText("Smart campus occupancy monitor", { selector: "p" })).toBeInTheDocument();

    const current = screen.getByRole("listitem", { current: "step" });
    expect(current).toHaveTextContent("In progress");

    const history = within(screen.getByRole("heading", { name: c.history }).closest("section")!);
    expect(history.getByText("Submitted proposal")).toBeInTheDocument();
    expect(history.getByText("Approved proposal")).toBeInTheDocument();
    expect(history.getByText("Approved to Supervisor assigned")).toBeInTheDocument();
    expect(screen.getByRole("row", { name: /Milestone 2/ })).toHaveTextContent("Submit");
  });

  it("says when the student has no project", async () => {
    renderAs("bruno", <ProjectDetailScreen />);

    expect(await screen.findByText(c.noProjectTitle)).toBeInTheDocument();
  });

  it("does not show another group's project", async () => {
    renderAs("bruno", <ProjectDetailScreen />, "id=1");

    expect(await screen.findByText(c.loadError)).toBeInTheDocument();
  });
});
