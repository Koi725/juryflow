import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { Notify, ToastProvider, useToast } from "./toast";
import { toastContent as c } from "@/data/toast/toast-content";

function Buttons() {
  const toast = useToast();
  return (
    <>
      <button onClick={() => toast.success("Saved it")}>ok</button>
      <button onClick={() => toast.error("Could not save")}>fail</button>
      <button onClick={() => toast.info("FYI")}>info</button>
    </>
  );
}

describe("toasts", () => {
  it("shows a success toast as a status message in the notifications region", async () => {
    render(<ToastProvider><Buttons /></ToastProvider>);

    await userEvent.click(screen.getByRole("button", { name: "ok" }));

    const region = screen.getByRole("region", { name: c.region });
    expect(region).toHaveTextContent("Saved it");
    expect(screen.getByRole("status")).toHaveTextContent("Saved it");
  });

  it("announces an error as an alert", async () => {
    render(<ToastProvider><Buttons /></ToastProvider>);

    await userEvent.click(screen.getByRole("button", { name: "fail" }));

    expect(screen.getByRole("alert")).toHaveTextContent("Could not save");
  });

  it("can be dismissed by hand", async () => {
    render(<ToastProvider><Buttons /></ToastProvider>);
    await userEvent.click(screen.getByRole("button", { name: "ok" }));

    await userEvent.click(screen.getByRole("button", { name: c.dismiss }));

    await waitFor(() => expect(screen.queryByText("Saved it")).not.toBeInTheDocument());
  });

  it("disappears by itself after its time, errors staying longer than successes", async () => {
    const before = { ...c.duration };
    c.duration.success = 150;
    c.duration.danger = 1500;
    try {
      render(<ToastProvider><Buttons /></ToastProvider>);
      await userEvent.click(screen.getByRole("button", { name: "ok" }));
      await userEvent.click(screen.getByRole("button", { name: "fail" }));

      await waitFor(() => expect(screen.queryByText("Saved it")).not.toBeInTheDocument(), { timeout: 4000 });
      expect(screen.getByText("Could not save")).toBeInTheDocument();

      await waitFor(() => expect(screen.queryByText("Could not save")).not.toBeInTheDocument(), { timeout: 5000 });
    } finally {
      Object.assign(c.duration, before);
    }
  });

  it("keeps only the latest few", async () => {
    render(<ToastProvider><Buttons /></ToastProvider>);
    for (let i = 0; i < c.maxVisible + 2; i += 1) await userEvent.click(screen.getByRole("button", { name: "info" }));

    await waitFor(() => expect(screen.getAllByText("FYI")).toHaveLength(c.maxVisible), { timeout: 4000 });
  });

  it("Notify raises one toast per message, and nothing for null", async () => {
    const { rerender } = render(<ToastProvider><Notify message={null} /></ToastProvider>);
    expect(screen.queryByRole("status")).not.toBeInTheDocument();

    rerender(<ToastProvider><Notify message="Decision saved." /></ToastProvider>);
    expect(await screen.findByRole("status")).toHaveTextContent("Decision saved.");

    rerender(<ToastProvider><Notify message="Decision saved." /></ToastProvider>);
    expect(screen.getAllByText("Decision saved.")).toHaveLength(1);
  });

  it("Notify falls back to an inline alert outside a toast region", () => {
    render(<Notify message="Saved." />);

    expect(screen.getByRole("status")).toHaveTextContent("Saved.");
  });

  it("Notify shows errors as danger alerts when inline", () => {
    render(<Notify message="Broke." tone="danger" />);

    expect(screen.getByRole("alert")).toHaveTextContent("Broke.");
  });
});
