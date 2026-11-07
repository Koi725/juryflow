import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { StudentDashboard } from "./student-dashboard";
import { studentDashboardContent as c } from "@/data/student-dashboard/student-dashboard-content";
import { renderAs } from "@/test-utils/render";

describe("StudentDashboard", () => {
  it("shows the project, the deadlines and the recent activity of the student's group", async () => {
    renderAs("ana", <StudentDashboard />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByText("Smart campus occupancy monitor")).toBeInTheDocument();
    expect(screen.getByText("In progress")).toBeInTheDocument();
    expect(screen.getByText("Carlos Mendes")).toBeInTheDocument();
    expect(screen.getByRole("row", { name: /Milestone 2/ })).toHaveTextContent("Open");
    expect(screen.getByRole("row", { name: /Milestone 1/ })).toHaveTextContent("Acknowledged");
    expect(screen.getByText("Acknowledged Milestone 1")).toBeInTheDocument();
  });

  it("offers a new proposal to a student without a project", async () => {
    renderAs("bruno", <StudentDashboard />);

    expect(await screen.findByText(c.emptyTitle)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: c.newProposal })).toBeInTheDocument();
  });
});
