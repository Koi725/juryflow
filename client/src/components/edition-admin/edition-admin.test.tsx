import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { EditionAdmin } from "./edition-admin";
import { editionAdminContent as c } from "@/data/edition-admin/edition-admin-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const marta = { userId: 1, role: "PROFESSOR" as const, admin: true };
const milestoneForm = () => within(screen.getByText(c.formAdd, { selector: "legend" }).closest("fieldset")!);
const card = (title: string | RegExp) => within(screen.getByRole("heading", { name: title }).closest("section")!);

describe("EditionAdmin", () => {
  it("lists the editions with comparison figures, milestones and criteria", async () => {
    renderAs("marta", <EditionAdmin />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    const editions = card(c.editionsCard);
    expect(await editions.findByRole("row", { name: /2026\/2027/ })).toHaveTextContent("7");
    expect(editions.getByRole("row", { name: /2025\/2026/ })).toHaveTextContent("14.6");

    expect(card(/Milestones and deadlines/).getByText("Final submission")).toBeInTheDocument();
    expect(card(/Assessment criteria/).getByDisplayValue("Report quality")).toBeInTheDocument();
  });

  it("validates a new edition and then creates it", async () => {
    renderAs("marta", <EditionAdmin />);
    await screen.findByRole("heading", { name: c.newEditionCard });

    await userEvent.click(screen.getByRole("button", { name: c.createEdition }));
    expect(await screen.findByText("Choose a course")).toBeInTheDocument();
    expect(screen.getByText("Use the format 2027/2028")).toBeInTheDocument();

    await userEvent.selectOptions(screen.getByLabelText(c.course), "1");
    await userEvent.type(screen.getByLabelText(c.academicYear), "2027/2028");
    await userEvent.click(screen.getByRole("button", { name: c.createEdition }));

    expect(await screen.findByText(c.editionCreated)).toBeInTheDocument();
    expect((await getServices().editions.listEditions()).map((e) => e.academicYear)).toContain("2027/2028");
  });

  it("refuses criteria whose weights do not add up to 100", async () => {
    renderAs("marta", <EditionAdmin />);
    const weight = await screen.findByLabelText(`${c.criterionWeight} 1`);

    await userEvent.clear(weight);
    await userEvent.type(weight, "40");
    await userEvent.click(screen.getByRole("button", { name: c.saveCriteria }));

    expect(await screen.findByText(/Weights add up to 110/)).toBeInTheDocument();
    expect((await getServices().editions.getSettings(2)).criteria[0].weight).toBe(30);
  });

  it("saves valid criteria", async () => {
    renderAs("marta", <EditionAdmin />);
    const weight = await screen.findByLabelText(`${c.criterionWeight} 1`);

    await userEvent.clear(weight);
    await userEvent.type(weight, "20");
    await userEvent.clear(screen.getByLabelText(`${c.criterionWeight} 3`));
    await userEvent.type(screen.getByLabelText(`${c.criterionWeight} 3`), "30");
    await userEvent.click(screen.getByRole("button", { name: c.saveCriteria }));

    expect(await screen.findByText(c.criteriaSaved)).toBeInTheDocument();
    expect((await getServices().editions.getSettings(2)).criteria.map((x) => x.weight)).toEqual([20, 30, 30, 20]);
  });

  it("adds a milestone with a deadline", async () => {
    renderAs("marta", <EditionAdmin />);
    await screen.findByText(c.formAdd, { selector: "legend" });

    await userEvent.type(milestoneForm().getByLabelText(new RegExp(`^${c.milestoneName}`)), "Milestone 3");
    await userEvent.type(milestoneForm().getByLabelText(new RegExp(c.milestoneDeadline)), "2027-05-28T12:00");
    await userEvent.click(screen.getByRole("button", { name: c.saveMilestone }));

    expect(await screen.findByText(c.milestoneSaved)).toBeInTheDocument();
    const names = (await getServices().editions.getSettings(2)).milestones.map((m) => m.name);
    expect(names).toContain("Milestone 3");
    expect(marta.admin).toBe(true);
  });

  it("refuses a second final submission", async () => {
    renderAs("marta", <EditionAdmin />);
    await screen.findByText(c.formAdd, { selector: "legend" });

    await userEvent.type(milestoneForm().getByLabelText(new RegExp(`^${c.milestoneName}`)), "Another final");
    await userEvent.selectOptions(milestoneForm().getByLabelText(c.milestoneType), "FINAL");
    await userEvent.type(milestoneForm().getByLabelText(new RegExp(c.milestoneDeadline)), "2027-06-01T12:00");
    await userEvent.click(screen.getByRole("button", { name: c.saveMilestone }));

    expect(await screen.findByText("The edition already has a final submission")).toBeInTheDocument();
  });
});
