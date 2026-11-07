import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { EditionComparison } from "./edition-comparison";
import { editionComparisonContent as c } from "@/data/edition-comparison/edition-comparison-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

describe("EditionComparison", () => {
  it("shows the editions of the first course side by side", async () => {
    renderAs("carlos", <EditionComparison />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    const table = within(await screen.findByRole("table"));
    expect(table.getByRole("columnheader", { name: "2026/2027" })).toBeInTheDocument();
    expect(table.getByRole("columnheader", { name: "2025/2026" })).toBeInTheDocument();
    expect(table.getByRole("row", { name: new RegExp(c.metrics.students) })).toHaveTextContent("24");
    expect(table.getByRole("row", { name: new RegExp(c.metrics.approvalRate) })).toHaveTextContent("71%");
    expect(table.getByRole("row", { name: new RegExp(c.metrics.averageGrade) })).toHaveTextContent("14.6");
    expect(table.getByRole("row", { name: new RegExp(c.metrics.daysToApproval) })).toHaveTextContent("6.2 days");
  });

  it("draws the grade distribution and the projects by state as bar charts", async () => {
    renderAs("carlos", <EditionComparison />);
    await screen.findByRole("table");

    const grades = within(screen.getByRole("list", { name: c.chartLabel(c.gradeChartCard, "2025/2026") }));
    expect(grades.getAllByRole("listitem").map((li) => li.textContent)).toEqual(["0-9.41", "9.5-13.44", "13.5-16.413", "16.5-208"]);
    const states = within(screen.getByRole("list", { name: c.chartLabel(c.stateChartCard, "2025/2026") }));
    expect(states.getByText("Closed").closest("li")).toHaveTextContent("10");
  });

  it("says so when an edition has no grades or projects yet", async () => {
    renderAs("carlos", <EditionComparison />);
    await screen.findByRole("table");

    expect(screen.getByText(c.noGrades)).toBeInTheDocument(); // 2026/2027 has no final grade yet
    expect(screen.getByRole("list", { name: c.chartLabel(c.stateChartCard, "2026/2027") })).toBeInTheDocument();
  });

  it("lists the caller's courses and loads the comparison of the chosen one", async () => {
    await getServices().editions.createEdition({ userId: 1, role: "PROFESSOR", admin: true }, { courseId: 2, academicYear: "2026/2027" });
    renderAs("carlos", <EditionComparison />);
    expect(await screen.findByText(c.noEditions)).toBeInTheDocument(); // LAB comes first and has no comparison data
    const compare = vi.spyOn(getServices().editions, "compareEditions");

    await userEvent.selectOptions(screen.getByLabelText(c.courseLabel), "1");

    expect(compare).toHaveBeenCalledWith(1);
    expect(await screen.findByRole("columnheader", { name: "2025/2026" })).toBeInTheDocument();
  });

  it("shows the problem when the comparison fails", async () => {
    vi.spyOn(getServices().editions, "compareEditions").mockRejectedValue(new Error("The server answered with status 404"));

    renderAs("carlos", <EditionComparison />);

    expect(await screen.findByText(c.loadError)).toBeInTheDocument();
    expect(screen.getByText(/status 404/)).toBeInTheDocument();
  });

  it("says so when the caller has no edition at all", async () => {
    vi.spyOn(getServices().editions, "listMyEditions").mockResolvedValue([]);

    renderAs("carlos", <EditionComparison />);

    expect(await screen.findByText(c.emptyTitle)).toBeInTheDocument();
  });
});
