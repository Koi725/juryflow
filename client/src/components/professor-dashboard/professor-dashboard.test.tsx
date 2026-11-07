import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { ProfessorDashboard } from "./professor-dashboard";
import { professorDashboardContent as c } from "@/data/professor-dashboard/professor-dashboard-content";
import { renderAs } from "@/test-utils/render";

const card = (title: string) => within(screen.getByRole("heading", { name: title }).closest("section")!);

describe("ProfessorDashboard", () => {
  it("lists pending proposals, supervised projects and juries", async () => {
    renderAs("carlos", <ProfessorDashboard />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();

    const pending = card(c.pendingCard);
    expect(await pending.findByText("Library seat booking app")).toBeInTheDocument();
    expect(pending.getByText("Student wellbeing check-in")).toBeInTheDocument();
    expect(pending.getAllByRole("link", { name: c.review })[0]).toHaveAttribute("href", `${c.proposalReviewHref.replace(/\/$/, "")}?id=2`);

    const supervised = card(c.supervisedCard);
    expect(supervised.getByRole("row", { name: /Campus energy dashboard/ })).toHaveTextContent("Review Milestone 1");
    expect(supervised.getByRole("row", { name: /Lab inventory tracker/ })).toHaveTextContent(c.waitingSchedule);
    expect(supervised.getByRole("row", { name: /Lab inventory tracker/ })).toHaveTextContent("Review Final submission");

    const juries = card(c.juriesCard);
    expect(juries.getByRole("row", { name: /Remote lab access portal/ })).toHaveTextContent(c.grade);
    expect(juries.getByRole("row", { name: /Parking guidance system/ })).toHaveTextContent(c.openSession);
  });

  it("is not available to students", async () => {
    renderAs("ana", <ProfessorDashboard />);

    expect(await screen.findByText(c.loadError)).toBeInTheDocument();
  });
});
