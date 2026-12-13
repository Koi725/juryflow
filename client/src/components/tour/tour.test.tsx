import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { Tour, hasSeenTour, markTourSeen, tourDisabled, tourRoleFor } from "./tour";
import { tourContent as c, tourSteps } from "@/data/tour/tour-content";

describe("Tour", () => {
  it("every role has a tour of 4 to 7 short steps, each with a title and a body", () => {
    for (const [role, steps] of Object.entries(tourSteps)) {
      expect(steps.length, role).toBeGreaterThanOrEqual(4);
      expect(steps.length, role).toBeLessThanOrEqual(7);
      for (const step of steps) {
        expect(step.title.length).toBeGreaterThan(0);
        expect(step.body.length).toBeLessThan(220);
      }
    }
  });

  it("maps a user to the student, professor or admin tour", () => {
    expect(tourRoleFor({ role: "STUDENT", admin: false })).toBe("student");
    expect(tourRoleFor({ role: "PROFESSOR", admin: false })).toBe("professor");
    expect(tourRoleFor({ role: "PROFESSOR", admin: true })).toBe("admin");
  });

  it("walks the steps with Next and Back and ends with Done", async () => {
    const onClose = vi.fn();
    render(<Tour role="student" onClose={onClose} />);
    const steps = tourSteps.student;

    const dialog = await screen.findByRole("dialog", { name: c.dialog });
    expect(dialog).toHaveTextContent(c.progress(1, steps.length));
    expect(dialog).toHaveTextContent(steps[0].title);
    expect(screen.queryByRole("button", { name: c.back })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: c.next }));
    expect(dialog).toHaveTextContent(steps[1].title);
    await userEvent.click(screen.getByRole("button", { name: c.back }));
    expect(dialog).toHaveTextContent(steps[0].title);

    for (let i = 1; i < steps.length; i += 1) await userEvent.click(screen.getByRole("button", { name: c.next }));
    expect(dialog).toHaveTextContent(c.progress(steps.length, steps.length));
    await userEvent.click(screen.getByRole("button", { name: c.finish }));

    expect(onClose).toHaveBeenCalledWith("finished");
  });

  it("can be skipped at any step, with the button or with Escape", async () => {
    const onClose = vi.fn();
    const { unmount } = render(<Tour role="professor" onClose={onClose} />);

    await userEvent.click(await screen.findByRole("button", { name: c.skip }));
    expect(onClose).toHaveBeenCalledWith("skipped");
    unmount();

    const again = vi.fn();
    render(<Tour role="admin" onClose={again} />);
    await screen.findByRole("dialog");
    await userEvent.keyboard("{Escape}");
    expect(again).toHaveBeenCalledWith("skipped");
  });

  it("moves with the arrow keys and keeps the focus on the primary button", async () => {
    render(<Tour role="student" onClose={() => undefined} />);
    await screen.findByRole("dialog");
    expect(screen.getByRole("button", { name: c.next })).toHaveFocus();

    await userEvent.keyboard("{ArrowRight}");
    expect(screen.getByRole("dialog")).toHaveTextContent(tourSteps.student[1].title);
    await userEvent.keyboard("{ArrowLeft}");
    expect(screen.getByRole("dialog")).toHaveTextContent(tourSteps.student[0].title);
  });

  it("keeps Tab inside the tour card", async () => {
    render(<Tour role="student" onClose={() => undefined} />);
    await screen.findByRole("dialog");

    await userEvent.tab();
    expect(screen.getByRole("dialog").contains(document.activeElement)).toBe(true);
    await userEvent.tab();
    expect(screen.getByRole("dialog").contains(document.activeElement)).toBe(true);
  });

  it("spotlights the element a step points at", async () => {
    render(
      <div>
        <a href="#x" data-tour="student-dashboard">Dashboard</a>
        <Tour role="student" onClose={() => undefined} />
      </div>,
    );
    await screen.findByRole("dialog");
    await userEvent.click(screen.getByRole("button", { name: c.next }));

    expect(screen.getByRole("dialog")).toHaveTextContent(tourSteps.student[1].title);
    expect(document.querySelector(".tour__spot")).not.toHaveClass("tour__spot--none");
  });
});

describe("remembering the tour per user", () => {
  it("is remembered for one user and not for another", () => {
    expect(hasSeenTour(1)).toBe(false);

    markTourSeen(1);

    expect(hasSeenTour(1)).toBe(true);
    expect(hasSeenTour(2)).toBe(false);
    expect(window.localStorage.getItem(`${c.storagePrefix}1`)).toBe("done");
  });

  it("can be switched off for automated runs", () => {
    window.localStorage.removeItem(c.disableKey);
    expect(tourDisabled()).toBe(false);

    window.localStorage.setItem(c.disableKey, "1");
    expect(tourDisabled()).toBe(true);
  });
});
