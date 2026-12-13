import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { getServices } from "@/services";
import { ConflictError } from "@/services/common/service-errors";
import { ProjectDetailScreen } from "./project-detail";
import { projectDetailContent as c } from "@/data/project-detail/project-detail-content";
import { renderAs } from "@/test-utils/render";

describe("ProjectDetail", () => {
  it("shows the timeline, the deliverables and the audit history of the student's project", async () => {
    renderAs("ana", <ProjectDetailScreen />);

    expect(await screen.findByRole("heading", { level: 1, name: c.title })).toBeInTheDocument();
    expect(await screen.findByText("Smart campus occupancy monitor", { selector: "p" })).toBeInTheDocument();

    // Two lists mark a current step: the lifecycle stepper and the status timeline.
    const [stepper, timeline] = screen.getAllByRole("listitem", { current: "step" });
    expect(stepper).toHaveTextContent("Deliverables");
    expect(timeline).toHaveTextContent("In progress");

    const history = within(screen.getByRole("heading", { name: c.history }).closest("section")!);
    expect(history.getByText("Submitted proposal")).toBeInTheDocument();
    expect(history.getByText("Approved proposal")).toBeInTheDocument();
    expect(history.getByText("Approved to Supervisor assigned")).toBeInTheDocument();
    expect(screen.getByRole("row", { name: /Milestone 2/ })).toHaveTextContent("Submit");
  });

  it("says when the student has no project", async () => {
    renderAs("bruno", <ProjectDetailScreen />);

    expect(await screen.findByText(c.noProjectTitle)).toBeInTheDocument();
  });

  it("does not show another group's project", async () => {
    renderAs("bruno", <ProjectDetailScreen />, "id=1");

    expect(await screen.findByText(c.loadError)).toBeInTheDocument();
  });

  it("tells a student the grade comes after closing, before the project is closed", async () => {
    renderAs("ana", <ProjectDetailScreen />);

    expect(await screen.findByText(c.grade.card)).toBeInTheDocument();
    expect(screen.getByText(c.grade.pending)).toBeInTheDocument();
  });

  it("shows the student their own final grade once the project is closed", async () => {
    const services = getServices();
    const carlos = { userId: 2, role: "PROFESSOR" as const, admin: false };
    await services.grading.submitScores(carlos, 7, { 25: { 1: 16, 2: 16, 3: 16, 4: 16 }, 26: { 1: 14, 2: 14, 3: 14, 4: 14 } });
    await services.minutes.closeProject(carlos, 7);

    renderAs("paulo", <ProjectDetailScreen />);

    expect(await screen.findByText(/\/ 20/)).toBeInTheDocument();
    expect(screen.queryByText(c.grade.pending)).not.toBeInTheDocument();
    expect(screen.getByText(/The project was closed on/)).toBeInTheDocument();
  });

  it("lets an administrator reassign the supervisor and shows it in the history", async () => {
    renderAs("marta", <ProjectDetailScreen />, "id=1");
    await screen.findByRole("heading", { name: c.supervisor.card });

    await userEvent.selectOptions(screen.getByLabelText(c.supervisor.label), "Sofia Lima");
    await userEvent.click(screen.getByRole("button", { name: c.supervisor.submit }));

    expect(await screen.findByText(c.supervisor.done("Sofia Lima"))).toBeInTheDocument();
    expect(await screen.findByText("Supervisor reassigned")).toBeInTheDocument();
    expect(screen.getByText("from Carlos Mendes (#2) to Sofia Lima (#4)")).toBeInTheDocument();
    expect(screen.getByText(c.supervisor.current("Sofia Lima"))).toBeInTheDocument();
  });

  it("does not offer reassignment to a plain professor, nor after the defence is scheduled", async () => {
    renderAs("carlos", <ProjectDetailScreen />, "id=1");
    await screen.findByRole("heading", { level: 1, name: c.title });
    expect(screen.queryByRole("heading", { name: c.supervisor.card })).not.toBeInTheDocument();
  });

  it("says the supervisor can no longer be changed once the defence is scheduled", async () => {
    renderAs("marta", <ProjectDetailScreen />, "id=6");

    expect(await screen.findByText(c.supervisor.locked)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: c.supervisor.submit })).not.toBeInTheDocument();
  });

  it("explains a server refusal in plain words", async () => {
    renderAs("marta", <ProjectDetailScreen />, "id=1");
    await screen.findByRole("heading", { name: c.supervisor.card });
    vi.spyOn(getServices().projects, "reassignSupervisor").mockRejectedValue(Object.assign(new ConflictError("raw", "SUPERVISOR_CHANGE_NOT_ALLOWED")));

    await userEvent.selectOptions(screen.getByLabelText(c.supervisor.label), "Sofia Lima");
    await userEvent.click(screen.getByRole("button", { name: c.supervisor.submit }));

    expect(await screen.findByText(/only be changed before the defence is scheduled/)).toBeInTheDocument();
  });
});
