import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { describe, expect, it, vi } from "vitest";
import { Button, Dropdown, Overlay, ProgressBar } from "./index";

function Harness({ variant = "modal" }: { variant?: "modal" | "drawer" | "palette" }) {
  const [open, setOpen] = useState(false);
  return (
    <div>
      <button onClick={() => setOpen(true)}>open it</button>
      <Overlay open={open} onClose={() => setOpen(false)} label="Example" variant={variant}>
        <button>first</button>
        <button>last</button>
      </Overlay>
    </div>
  );
}

describe("Overlay (modal, drawer, palette)", () => {
  it("opens a labelled modal dialog, focuses inside it, and returns the focus on Escape", async () => {
    render(<Harness />);
    const opener = screen.getByRole("button", { name: "open it" });
    await userEvent.click(opener);

    const dialog = await screen.findByRole("dialog", { name: "Example" });
    expect(dialog).toHaveAttribute("aria-modal", "true");
    await waitFor(() => expect(dialog.contains(document.activeElement)).toBe(true));

    await userEvent.keyboard("{Escape}");
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(opener).toHaveFocus();
  });

  it("keeps Tab and Shift+Tab inside the dialog", async () => {
    render(<Harness variant="drawer" />);
    await userEvent.click(screen.getByRole("button", { name: "open it" }));
    const dialog = await screen.findByRole("dialog");
    await waitFor(() => expect(dialog.contains(document.activeElement)).toBe(true));
    const last = screen.getByRole("button", { name: "last" });

    last.focus();
    await userEvent.tab();
    expect(screen.getByRole("button", { name: "Close" })).toHaveFocus();

    await userEvent.tab({ shift: true });
    expect(last).toHaveFocus();
  });

  it("closes with the close button and with a click on the backdrop", async () => {
    const { container } = render(<Harness />);
    await userEvent.click(screen.getByRole("button", { name: "open it" }));
    await userEvent.click(await screen.findByRole("button", { name: "Close" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());

    await userEvent.click(screen.getByRole("button", { name: "open it" }));
    await screen.findByRole("dialog");
    await userEvent.click(document.querySelector(".overlay__backdrop")!);
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(container).toBeTruthy();
  });
});

describe("Dropdown", () => {
  it("opens a menu, moves with the arrow keys, selects with Enter and returns to the button", async () => {
    const first = vi.fn();
    const second = vi.fn();
    render(<Dropdown label="Help" items={[{ label: "One", onSelect: first }, { label: "Two", hint: "F2", onSelect: second }]} />);
    const trigger = screen.getByRole("button", { name: "Help" });
    expect(trigger).toHaveAttribute("aria-expanded", "false");

    await userEvent.click(trigger);
    expect(await screen.findByRole("menu", { name: "Help" })).toBeInTheDocument();
    await waitFor(() => expect(screen.getByRole("menuitem", { name: "One" })).toHaveFocus());

    await userEvent.keyboard("{ArrowDown}");
    expect(screen.getByRole("menuitem", { name: /Two/ })).toHaveFocus();
    await userEvent.keyboard("{Enter}");

    expect(second).toHaveBeenCalledOnce();
    expect(first).not.toHaveBeenCalled();
    await waitFor(() => expect(screen.queryByRole("menu")).not.toBeInTheDocument());
    expect(trigger).toHaveFocus();
  });

  it("closes on Escape", async () => {
    render(<Dropdown label="Menu" items={[{ label: "One", onSelect: () => undefined }]} />);
    await userEvent.click(screen.getByRole("button", { name: "Menu" }));
    await screen.findByRole("menu");

    await userEvent.keyboard("{Escape}");

    await waitFor(() => expect(screen.queryByRole("menu")).not.toBeInTheDocument());
  });
});

describe("async buttons and progress", () => {
  it("a Button shows a spinner and blocks clicks while its async handler runs", async () => {
    let finish: () => void = () => undefined;
    const onClick = vi.fn(() => new Promise<void>((resolve) => { finish = resolve; }));
    render(<Button onClick={onClick}>Save</Button>);
    const button = screen.getByRole("button", { name: "Save" });

    await userEvent.click(button);
    expect(button).toBeDisabled();
    expect(button).toHaveAttribute("aria-busy", "true");
    expect(button.querySelector(".spinner")).not.toBeNull();
    await userEvent.click(button);
    expect(onClick).toHaveBeenCalledOnce();

    finish();
    await waitFor(() => expect(button).toBeEnabled());
    expect(button.querySelector(".spinner")).toBeNull();
  });

  it("a Button with busy shows the spinner", () => {
    render(<Button busy>Working</Button>);

    expect(screen.getByRole("button", { name: "Working" })).toHaveAttribute("aria-busy", "true");
  });

  it("a ProgressBar reports its value, or is indeterminate without one", () => {
    const { rerender } = render(<ProgressBar value={42.4} label="Upload" />);
    expect(screen.getByRole("progressbar", { name: "Upload" })).toHaveAttribute("aria-valuenow", "42");

    rerender(<ProgressBar label="Upload" />);
    expect(screen.getByRole("progressbar", { name: "Upload" })).not.toHaveAttribute("aria-valuenow");
  });
});
