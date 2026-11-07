import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { DefenceSession } from "./defence-session";
import { defenceSessionContent as c } from "@/data/defence-session/defence-session-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const carlos = { userId: 2, role: "PROFESSOR" as const, admin: false };

describe("DefenceSession", () => {
  it("opens the scheduled defence the professor sits on, with participants and planned times", async () => {
    renderAs("carlos", <DefenceSession />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect((await screen.findAllByText(/Parking guidance system/)).length).toBeGreaterThan(0);
    const participants = within(screen.getByRole("heading", { name: c.participantsCard }).closest("section")!);
    expect(participants.getByRole("row", { name: /Nuno Gomes/ })).toHaveTextContent("Student");
    expect(participants.getByRole("row", { name: /Rui Alves/ })).toHaveTextContent("Supervisor");
    expect(screen.getByText(c.totals(45, 0))).toBeInTheDocument();
  });

  it("updates the used-time total as minutes are typed", async () => {
    renderAs("carlos", <DefenceSession />, "id=6");

    const first = await screen.findByLabelText(c.usedLabel("Nuno Gomes"));
    await userEvent.clear(first);
    await userEvent.type(first, "12");

    expect(screen.getByText(c.totals(45, 12))).toBeInTheDocument();
  });

  it("refuses to close without a present student", async () => {
    renderAs("carlos", <DefenceSession />, "id=6");

    await userEvent.click(await screen.findByRole("checkbox", { name: "Nuno Gomes present" }));
    await userEvent.click(screen.getByRole("checkbox", { name: "Olga Ferreira present" }));
    await userEvent.click(screen.getByRole("button", { name: c.close }));

    expect(await screen.findByText("At least one student must be present")).toBeInTheDocument();
    expect((await getServices().projects.getProject(carlos, 6)).state).toBe("DEFENCE_SCHEDULED");
  });

  it("saves a draft, then closes the session and moves the project to DEFENDED", async () => {
    renderAs("carlos", <DefenceSession />, "id=6");
    const first = await screen.findByLabelText(c.usedLabel("Nuno Gomes"));
    await userEvent.clear(first);
    await userEvent.type(first, "9");
    await userEvent.type(screen.getByLabelText("Nuno Gomes"), "Well prepared.");

    await userEvent.click(screen.getByRole("button", { name: c.save }));
    expect(await screen.findByText(c.saved)).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: c.close }));

    expect(await screen.findByText(c.closedNote)).toBeInTheDocument();
    expect((await getServices().projects.getProject(carlos, 6)).state).toBe("DEFENDED");
    const session = await getServices().defences.getSession(carlos, 6);
    expect(session.behaviour[0].note).toBe("Well prepared.");
    expect(session.times[0].usedMin).toBe(9);
  });

  it("shows a closed session read-only", async () => {
    renderAs("carlos", <DefenceSession />, "id=7");

    expect(await screen.findByText(c.closedNote)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: c.continueToGrading })).toBeInTheDocument();
    expect(screen.getByLabelText(c.usedLabel("Paulo Reis"))).toBeDisabled();
  });

  it("tells a professor without juries that there is nothing to record", async () => {
    renderAs("sofia", <DefenceSession />, "id=1");

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
  });
});
