import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { GradingSheetScreen } from "./grading-sheet";
import { gradingSheetContent as c } from "@/data/grading-sheet/grading-sheet-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const carlos = { userId: 2, role: "PROFESSOR" as const, admin: false };
const summary = () => within(screen.getByRole("heading", { name: c.summaryCard }).closest("section")!);
const score = (student: string, criterion: string) => screen.getByLabelText(c.scoreLabel(student, criterion));

async function fillAll(value: string) {
  for (const student of ["Paulo Reis", "Rita Sousa"]) {
    for (const criterion of ["Report quality", "Technical solution", "Presentation", "Answers to questions"]) {
      await userEvent.type(score(student, criterion), value);
    }
  }
}

describe("GradingSheet", () => {
  it("opens the defence to grade with empty own scores and the others' submitted grades", async () => {
    renderAs("carlos", <GradingSheetScreen />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByLabelText(c.scoreLabel("Paulo Reis", "Report quality"))).toHaveValue(null);
    const row = summary().getByRole("row", { name: /Paulo Reis/ });
    expect(row).toHaveTextContent("15.1"); // Marta
    expect(row).toHaveTextContent("16.1"); // Rui
    expect(row).toHaveTextContent(c.waiting); // Carlos has not scored yet
  });

  it("computes my weighted average and the final grade live while typing", async () => {
    renderAs("carlos", <GradingSheetScreen />, "id=7");
    await screen.findByLabelText(c.scoreLabel("Paulo Reis", "Report quality"));

    await fillAll("12");

    const mine = screen.getByRole("row", { name: new RegExp(c.myAverage) });
    expect(mine).toHaveTextContent("12.0");
    // final = mean(15.1, 16.1, 12) = 14.4
    expect(summary().getByRole("row", { name: /Paulo Reis/ })).toHaveTextContent("14.4");
    expect(summary().getByRole("row", { name: /Paulo Reis/ })).not.toHaveTextContent(c.provisional);
  });

  it("flags a score outside the scale", async () => {
    renderAs("carlos", <GradingSheetScreen />, "id=7");

    await userEvent.type(await screen.findByLabelText(c.scoreLabel("Paulo Reis", "Report quality")), "25");

    expect(await screen.findByText("Between 0 and 20")).toBeInTheDocument();
  });

  it("refuses to submit an incomplete sheet", async () => {
    renderAs("carlos", <GradingSheetScreen />, "id=7");

    await userEvent.type(await screen.findByLabelText(c.scoreLabel("Paulo Reis", "Report quality")), "14");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText("Fill in every score before submitting")).toBeInTheDocument();
    expect((await getServices().projects.getProject(carlos, 7)).state).toBe("DEFENDED");
  });

  it("saves a draft", async () => {
    renderAs("carlos", <GradingSheetScreen />, "id=7");

    await userEvent.type(await screen.findByLabelText(c.scoreLabel("Paulo Reis", "Report quality")), "14");
    await userEvent.click(screen.getByRole("button", { name: c.saveDraft }));

    expect(await screen.findByText(c.draftSaved)).toBeInTheDocument();
  });

  it("submits the last sheet: the project becomes GRADED and the sheet locks", async () => {
    renderAs("carlos", <GradingSheetScreen />, "id=7");
    await screen.findByLabelText(c.scoreLabel("Paulo Reis", "Report quality"));

    await fillAll("12");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText(c.gradedMessage)).toBeInTheDocument();
    expect((await getServices().projects.getProject(carlos, 7)).state).toBe("GRADED");
    expect(await screen.findByText(c.lockedNote)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: c.submit })).not.toBeInTheDocument();
  });

  it("says there is nothing to grade for a professor without a finished defence", async () => {
    renderAs("sofia", <GradingSheetScreen />);

    expect(await screen.findByText(c.emptyTitle)).toBeInTheDocument();
  });
});
