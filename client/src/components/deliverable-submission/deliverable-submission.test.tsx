import { fireEvent, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { DeliverableSubmission } from "./deliverable-submission";
import { deliverableSubmissionContent as c } from "@/data/deliverable-submission/deliverable-submission-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const pdf = (name = "milestone-2.pdf") => new File(["x".repeat(2048)], name, { type: "application/pdf" });

describe("DeliverableSubmission", () => {
  it("shows the milestone, its deadline and the submission form", async () => {
    renderAs("ana", <DeliverableSubmission />, "milestone=2");

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByLabelText(new RegExp(c.file))).toBeInTheDocument();
    expect(screen.getByRole("combobox", { name: c.milestoneSelect })).toHaveValue("2");
    expect(screen.getByText("6 days")).toBeInTheDocument();
  });

  it("requires a file", async () => {
    renderAs("ana", <DeliverableSubmission />, "milestone=2");

    await userEvent.click(await screen.findByRole("button", { name: c.submit }));

    expect(await screen.findByText("Choose a file to submit")).toBeInTheDocument();
  });

  it("rejects a file of the wrong type", async () => {
    renderAs("ana", <DeliverableSubmission />, "milestone=2");

    fireEvent.change(await screen.findByLabelText(new RegExp(c.file)), { target: { files: [new File(["x"], "notes.txt")] } });
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText(/Only .pdf or .zip/)).toBeInTheDocument();
  });

  it("submits the deliverable to the mock store", async () => {
    renderAs("ana", <DeliverableSubmission />, "milestone=2");

    fireEvent.change(await screen.findByLabelText(new RegExp(c.file)), { target: { files: [pdf()] } });
    await userEvent.type(screen.getByLabelText(c.notes), "Added the API");
    await userEvent.click(screen.getByRole("button", { name: c.submit }));

    expect(await screen.findByText(c.success)).toBeInTheDocument();
    const rows = await getServices().deliverables.listForProject({ userId: 11, role: "STUDENT", admin: false }, 1);
    expect(rows[1].submission).toMatchObject({ fileName: "milestone-2.pdf", status: "SUBMITTED", notes: "Added the API" });
    await waitFor(() => expect(screen.getByText("milestone-2.pdf")).toBeInTheDocument());
  });

  it("explains why an acknowledged deliverable cannot be replaced", async () => {
    renderAs("ana", <DeliverableSubmission />, "milestone=1");

    expect(await screen.findByText(c.blocked.ACKNOWLEDGED)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: c.submit })).not.toBeInTheDocument();
  });

  it("shows the supervisor's comments", async () => {
    renderAs("ana", <DeliverableSubmission />, "milestone=1");

    expect(await screen.findByText("Please detail the data model.")).toBeInTheDocument();
  });

  it("downloads the current file of the submission", async () => {
    const bridge = vi.fn(async () => ({ saved: true, path: "C:\\file.pdf" }));
    window.juryflow = { appVersion: "0.1.0", config: {}, saveFile: bridge };
    renderAs("ana", <DeliverableSubmission />, "milestone=1");

    await userEvent.click(await screen.findByRole("button", { name: "milestone-1.pdf" }));

    await vi.waitFor(() => expect(bridge).toHaveBeenCalledWith("milestone-1.pdf", expect.any(ArrayBuffer)));
    delete window.juryflow;
  });
});
