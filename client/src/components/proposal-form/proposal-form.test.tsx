import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { ProposalForm } from "./proposal-form";
import { proposalFormContent as c } from "@/data/proposal-form/proposal-form-content";
import { getServices } from "@/services";
import { routerMock } from "@/test-utils/navigation-mock";
import { renderAs } from "@/test-utils/render";

describe("ProposalForm", () => {
  it("shows the empty form to a student without a project", async () => {
    renderAs("bruno", <ProposalForm />);

    expect(await screen.findByRole("heading", { level: 1, name: c.titleNew })).toBeInTheDocument();
    expect(screen.getByLabelText(new RegExp(c.theme))).toBeInTheDocument();
    expect(await screen.findByRole("row", { name: /Bruno Santos/ })).toHaveTextContent(c.you);
  });

  it("validates the fields before submitting", async () => {
    renderAs("bruno", <ProposalForm />);

    await userEvent.click(await screen.findByRole("button", { name: c.submitNew }));

    expect(await screen.findByText(/Theme must have/)).toBeInTheDocument();
    expect(screen.getByText(/Summary must have/)).toBeInTheDocument();
    expect(screen.getByText(/A group has 2 to 5 students/)).toBeInTheDocument();
    expect(routerMock.push).not.toHaveBeenCalled();
  });

  it("creates the proposal in the mock store and opens the project", async () => {
    renderAs("bruno", <ProposalForm />);

    await userEvent.type(await screen.findByLabelText(new RegExp(c.theme)), "Smart irrigation controller");
    await userEvent.type(screen.getByLabelText(new RegExp(c.summary)), "A controller that waters the campus gardens using soil sensors and the forecast.");
    await userEvent.selectOptions(screen.getByLabelText(c.addLabel), screen.getByRole("option", { name: /Quim Barros/ }));
    await userEvent.click(screen.getByRole("button", { name: c.addButton }));
    await userEvent.click(screen.getByRole("button", { name: c.submitNew }));

    await waitFor(() => expect(routerMock.push).toHaveBeenCalledWith(c.projectHref));
    const created = await getServices().projects.getMyProject({ userId: 12, role: "STUDENT", admin: false });
    expect(created?.state).toBe("PROPOSED");
    expect(created?.members.map((m) => m.fullName)).toEqual(["Bruno Santos", "Quim Barros"]);
  });

  it("blocks a student who already has a project", async () => {
    renderAs("ana", <ProposalForm />);

    expect(await screen.findByText(c.blockedTitle)).toBeInTheDocument();
    expect(screen.queryByLabelText(new RegExp(c.theme))).not.toBeInTheDocument();
  });

  it("lets the group edit and resubmit after changes were requested", async () => {
    const { projects } = getServices();
    const carlos = { userId: 2, role: "PROFESSOR" as const, admin: false };
    await projects.decideProposal(carlos, 3, { decision: "REQUEST_CHANGES", comment: "Describe the privacy rules." });
    renderAs("gina", <ProposalForm />);

    expect(await screen.findByRole("heading", { level: 1, name: c.titleEdit })).toBeInTheDocument();
    expect(screen.getByText("Describe the privacy rules.")).toBeInTheDocument();
    const members = within(screen.getByRole("table"));
    expect(await members.findByText(/Hugo Faria/)).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: c.submitEdit }));

    await waitFor(() => expect(routerMock.push).toHaveBeenCalledWith(c.projectHref));
    expect((await projects.getProject(carlos, 3)).state).toBe("PROPOSED");
  });
});
