import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { ProposalReview } from "./proposal-review";
import { proposalReviewContent as c } from "@/data/proposal-review/proposal-review-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const carlos = { userId: 2, role: "PROFESSOR" as const, admin: false };

describe("ProposalReview", () => {
  it("opens the first pending proposal and offers to start the evaluation", async () => {
    renderAs("carlos", <ProposalReview />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByText(c.startTitle)).toBeInTheDocument();
    expect(screen.queryByRole("radio")).not.toBeInTheDocument();
  });

  it("starts the evaluation, which changes the state in the mock store and offers the three decisions", async () => {
    renderAs("carlos", <ProposalReview />, "id=2");

    await userEvent.click(await screen.findByRole("button", { name: c.start }));

    expect(await screen.findByRole("radio", { name: /Approve/ })).toBeInTheDocument();
    expect(screen.getByRole("radio", { name: /Reject/ })).toBeInTheDocument();
    expect(screen.getByRole("radio", { name: /Request changes/ })).toBeInTheDocument();
    expect((await getServices().projects.getProject(carlos, 2)).state).toBe("UNDER_EVALUATION");
  });

  it("approves a proposal with a supervisor and records two history entries", async () => {
    renderAs("carlos", <ProposalReview />, "id=3");

    await userEvent.click(await screen.findByRole("radio", { name: /Approve/ }));
    await userEvent.selectOptions(screen.getByLabelText(new RegExp(c.supervisorLabel)), screen.getByRole("option", { name: "Rui Alves" }));
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText(c.done)).toBeInTheDocument();
    const project = await getServices().projects.getProject(carlos, 3);
    expect(project.state).toBe("SUPERVISOR_ASSIGNED");
    expect(project.supervisor?.fullName).toBe("Rui Alves");
    const events = await getServices().projects.listEvents(carlos, 3);
    expect(events.slice(0, 2).map((e) => e.toState)).toEqual(["SUPERVISOR_ASSIGNED", "APPROVED"]);
  });

  it("requires a comment to request changes and then saves it", async () => {
    renderAs("carlos", <ProposalReview />, "id=3");

    await userEvent.click(await screen.findByRole("radio", { name: /Request changes/ }));
    await userEvent.click(screen.getByRole("button", { name: c.submit }));
    expect(await screen.findByText(/Explain the decision/)).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText(new RegExp(c.commentLabel)), "Describe the privacy rules.");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    await waitFor(async () => expect((await getServices().projects.getProject(carlos, 3)).state).toBe("CHANGES_REQUESTED"));
    expect((await getServices().projects.getProject(carlos, 3)).reviewComment).toBe("Describe the privacy rules.");
  });

  it("rejects a proposal and only shows the read-only note afterwards", async () => {
    renderAs("carlos", <ProposalReview />, "id=3");

    await userEvent.click(await screen.findByRole("radio", { name: /Reject/ }));
    await userEvent.type(screen.getByLabelText(new RegExp(c.commentLabel)), "Out of scope for this course.");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText(c.readOnlyTitle)).toBeInTheDocument();
    expect(screen.queryByRole("radio")).not.toBeInTheDocument();
    const history = within(screen.getByRole("heading", { name: c.historyCard }).closest("section")!);
    expect(history.getByText("Rejected proposal")).toBeInTheDocument();
  });

  it("offers no decision for a project that is already running", async () => {
    renderAs("carlos", <ProposalReview />, "id=1");

    expect(await screen.findByText(c.readOnlyTitle)).toBeInTheDocument();
  });
});
