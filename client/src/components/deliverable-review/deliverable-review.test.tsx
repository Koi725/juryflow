import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { DeliverableReview } from "./deliverable-review";
import { deliverableReviewContent as c } from "@/data/deliverable-review/deliverable-review-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const carlos = { userId: 2, role: "PROFESSOR" as const, admin: false };

describe("DeliverableReview", () => {
  it("opens the first submission awaiting review", async () => {
    renderAs("carlos", <DeliverableReview />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByRole("option", { name: /Campus energy dashboard - Milestone 1/ })).toBeInTheDocument();
    expect(screen.getByText("Data model and first API sketch.")).toBeInTheDocument();
    expect(screen.getByText(/energy-milestone-1.pdf/)).toBeInTheDocument();
    expect(screen.getByText("Data model and first API sketch.")).toBeInTheDocument();
  });

  it("validates and sends a comment", async () => {
    renderAs("carlos", <DeliverableReview />, "submission=2");

    await userEvent.type(await screen.findByLabelText(c.commentLabel), "ok");
    await userEvent.click(screen.getByRole("button", { name: c.sendComment }));
    expect(await screen.findByText(/Write 3 to 1000 characters/)).toBeInTheDocument();

    await userEvent.clear(screen.getByLabelText(c.commentLabel));
    await userEvent.type(screen.getByLabelText(c.commentLabel), "Add the error codes to the API.");
    await userEvent.click(screen.getByRole("button", { name: c.sendComment }));

    expect(await screen.findByText(c.commentSent)).toBeInTheDocument();
    expect(await screen.findAllByText("Add the error codes to the API.")).not.toHaveLength(0);
  });

  it("acknowledges the deliverable and then shows it read-only", async () => {
    renderAs("carlos", <DeliverableReview />, "submission=2");

    await userEvent.click(await screen.findByRole("button", { name: c.acknowledge }));

    expect(await screen.findByText(c.closedNote)).toBeInTheDocument();
    const rows = await getServices().deliverables.listForProject(carlos, 4);
    expect(rows[0].submission?.status).toBe("ACKNOWLEDGED");
    const history = await getServices().projects.listEvents(carlos, 4);
    expect(history[0].action).toBe("Acknowledged Milestone 1");
  });

  it("refuses a submission of someone else's project", async () => {
    renderAs("rui", <DeliverableReview />, "submission=2");

    expect(await screen.findByText(c.loadError)).toBeInTheDocument();
  });
});
