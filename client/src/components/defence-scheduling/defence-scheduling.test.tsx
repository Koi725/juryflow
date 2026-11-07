import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { DefenceScheduling } from "./defence-scheduling";
import { defenceSchedulingContent as c } from "@/data/defence-scheduling/defence-scheduling-content";
import { getServices } from "@/services";
import { renderAs } from "@/test-utils/render";

const carlos = { userId: 2, role: "PROFESSOR" as const, admin: false };


describe("DefenceScheduling", () => {
  it("lists the projects ready for a defence and the schedule overview", async () => {
    renderAs("carlos", <DefenceScheduling />, "id=5");

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    const ready = within(await screen.findByRole("heading", { name: c.readyCard }).then((h) => h.closest("section")!));
    expect(ready.getByRole("row", { name: /Lab inventory tracker/ })).toHaveTextContent(c.notScheduled);
    expect(ready.getByRole("row", { name: /Parking guidance system/ })).toHaveTextContent("2027");
    expect(screen.getByRole("heading", { name: c.overviewCard })).toBeInTheDocument();
  });

  it("validates the form", async () => {
    renderAs("carlos", <DefenceScheduling />, "id=5");

    await userEvent.click(await screen.findByRole("button", { name: c.save }));

    expect(await screen.findByText("Choose the date")).toBeInTheDocument();
    expect(screen.getByText("Choose the start time")).toBeInTheDocument();
    expect(screen.getByText(/Room must have/)).toBeInTheDocument();
    expect(screen.getByText("Choose 3 jury members")).toBeInTheDocument();
  });

  it("schedules the defence, moving the project to DEFENCE_SCHEDULED", async () => {
    renderAs("carlos", <DefenceScheduling />, "id=5");

    await userEvent.type(await screen.findByLabelText(new RegExp(c.date)), "2027-06-23");
    await userEvent.type(screen.getByLabelText(new RegExp(c.time)), "10:00");
    await userEvent.type(screen.getByLabelText(new RegExp(c.room)), "Room A1.02");
    await userEvent.selectOptions(screen.getByLabelText(new RegExp(c.juryMember(1))), "1");
    await userEvent.selectOptions(screen.getByLabelText(new RegExp(c.juryMember(2))), "3");
    await userEvent.selectOptions(screen.getByLabelText(new RegExp(c.juryMember(3))), "4");
    await userEvent.click(screen.getByRole("button", { name: c.save }));

    expect(await screen.findByText(c.saved)).toBeInTheDocument();
    expect((await getServices().projects.getProject(carlos, 5)).state).toBe("DEFENCE_SCHEDULED");
  });

  it("reports a jury member who is double-booked", async () => {
    renderAs("carlos", <DefenceScheduling />, "id=5");

    await userEvent.type(await screen.findByLabelText(new RegExp(c.date)), "2027-06-18");
    await userEvent.type(screen.getByLabelText(new RegExp(c.time)), "10:30");
    await userEvent.type(screen.getByLabelText(new RegExp(c.room)), "Room A1.02");
    await userEvent.selectOptions(screen.getByLabelText(new RegExp(c.juryMember(1))), "1");
    await userEvent.selectOptions(screen.getByLabelText(new RegExp(c.juryMember(2))), "3");
    await userEvent.selectOptions(screen.getByLabelText(new RegExp(c.juryMember(3))), "4");
    await userEvent.click(screen.getByRole("button", { name: c.save }));

    expect(await screen.findByText(/already sits on another jury/)).toBeInTheDocument();
    expect((await getServices().projects.getProject(carlos, 5)).state).toBe("FINAL_SUBMITTED");
  });

  it("locks the form for a professor who is not the supervisor", async () => {
    renderAs("rui", <DefenceScheduling />, "id=5");

    expect(await screen.findByText(c.noRights)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: c.save })).toBeDisabled();
  });

});
